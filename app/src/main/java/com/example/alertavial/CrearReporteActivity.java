package com.example.alertavial;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Base64;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.RatingBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.alertavial.database.AdminSQLiteOpenHelper;
import com.example.alertavial.model.AlertaVial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CrearReporteActivity extends AppCompatActivity {

    private static final int REQ_CAMERA = 2001;

    private Spinner spCategoria;
    private EditText etTitulo, etDescripcion;
    private RatingBar rbUrgencia;
    private RadioGroup rgTipo;
    private RadioButton rbConFoto;
    private LinearLayout layoutBotonesFoto;
    private ImageView ivPreview;
    private CheckBox cbNotificarMuni, cbGuardarOffline;
    private ProgressBar pbGuardar;

    private double latitud, longitud;
    private String comuna;
    private String imagenBase64 = "";

    private FirebaseFirestore db;
    private AdminSQLiteOpenHelper sqliteHelper;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<Intent> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getExtras() != null) {
                    Bitmap foto = (Bitmap) result.getData().getExtras().get("data");
                    if (foto != null) {
                        ivPreview.setImageBitmap(foto);
                        comprimirImagenEnSegundoPlano(foto);
                    }
                }
            });

    private final ActivityResultLauncher<Intent> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        try {
                            InputStream is = getContentResolver().openInputStream(uri);
                            Bitmap bmp = BitmapFactory.decodeStream(is);
                            ivPreview.setImageBitmap(bmp);
                            comprimirImagenEnSegundoPlano(bmp);
                        } catch (Exception e) {
                            Toast.makeText(this, "No se pudo cargar la imagen", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crear_reporte);

        db = FirebaseFirestore.getInstance();
        sqliteHelper = new AdminSQLiteOpenHelper(this);

        latitud = getIntent().getDoubleExtra("latitud", -33.5922);
        longitud = getIntent().getDoubleExtra("longitud", -70.6996);
        comuna = getIntent().getStringExtra("comuna");
        if (comuna == null) comuna = "San Bernardo";

        TextView tvCoords = findViewById(R.id.tvCoordsReporte);
        tvCoords.setText(String.format("Comuna: %s (%.4f, %.4f)", comuna, latitud, longitud));

        spCategoria = findViewById(R.id.spCategoria);
        etTitulo = findViewById(R.id.etTituloReporte);
        etDescripcion = findViewById(R.id.etDescripcionReporte);
        rbUrgencia = findViewById(R.id.rbUrgencia);
        rgTipo = findViewById(R.id.rgTipoPublicacion);
        rbConFoto = findViewById(R.id.rbConFoto);
        layoutBotonesFoto = findViewById(R.id.layoutBotonesFoto);
        ivPreview = findViewById(R.id.ivPreviewFoto);
        cbNotificarMuni = findViewById(R.id.cbNotificarMuni);
        cbGuardarOffline = findViewById(R.id.cbGuardarOffline);
        pbGuardar = findViewById(R.id.pbGuardarReporte);

        cbNotificarMuni.setText("Notificar alerta a Municipalidad de " + comuna);

        String[] categorias = {
                "Acera en mal estado",
                "Poste de luz apagado / dañado",
                "Bache o evento en calzada",
                "Semáforo fuera de servicio",
                "Alcantarilla sin tapa / riesgo peatonal"
        };
        ArrayAdapter<String> spAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categorias);
        spCategoria.setAdapter(spAdapter);

        rgTipo.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbConFoto) {
                layoutBotonesFoto.setVisibility(View.VISIBLE);
            } else {
                layoutBotonesFoto.setVisibility(View.GONE);
                imagenBase64 = "";
            }
        });

        findViewById(R.id.btnTomarFoto).setOnClickListener(v -> verificarPermisoYCamara());
        findViewById(R.id.btnElegirGaleria).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            galleryLauncher.launch(intent);
        });

        findViewById(R.id.btnPublicarAlerta).setOnClickListener(v -> validarYVerificarDuplicados());
        findViewById(R.id.btnSoloGuardarLocal).setOnClickListener(v -> guardarSoloEnSQLite());
    }

    private void verificarPermisoYCamara() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        } else {
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            cameraLauncher.launch(intent);
        }
    }

    private void comprimirImagenEnSegundoPlano(Bitmap original) {
        pbGuardar.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            Bitmap escalado = Bitmap.createScaledBitmap(original, 400, 400, true);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            escalado.compress(Bitmap.CompressFormat.JPEG, 60, baos);
            String base64 = Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT);

            mainHandler.post(() -> {
                imagenBase64 = base64;
                pbGuardar.setVisibility(View.GONE);
                Toast.makeText(this, "Fotografía procesada en segundo plano", Toast.LENGTH_SHORT).show();
            });
        });
    }

    private AlertaVial construirObjetoAlerta() {
        String titulo = etTitulo.getText().toString().trim();
        String desc = etDescripcion.getText().toString().trim();

        if (TextUtils.isEmpty(titulo)) {
            etTitulo.setError("Ingrese un título");
            return null;
        }
        if (TextUtils.isEmpty(desc)) {
            etDescripcion.setError("Ingrese una descripción");
            return null;
        }
        if (rbConFoto.isChecked() && TextUtils.isEmpty(imagenBase64)) {
            Toast.makeText(this, "Capture una foto o seleccione 'Solo Texto en Mapa'", Toast.LENGTH_SHORT).show();
            return null;
        }

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        AlertaVial alerta = new AlertaVial();
        alerta.setTitulo(titulo);
        alerta.setDescripcion(desc);
        alerta.setCategoria(spCategoria.getSelectedItem().toString());
        alerta.setUrgencia(rbUrgencia.getRating());
        alerta.setTipoReporte(rbConFoto.isChecked() ? "Con Fotografía" : "Solo Texto");
        alerta.setImagenBase64(rbConFoto.isChecked() ? imagenBase64 : "");
        alerta.setLatitud(latitud);
        alerta.setLongitud(longitud);
        alerta.setComuna(comuna);
        alerta.setEstadoMunicipal(cbNotificarMuni.isChecked()
                ? "Notificado a Municipalidad de " + comuna
                : "Publicado en mapa vecinal");
        alerta.setAutorUid(user != null ? user.getUid() : "anonimo");
        alerta.setAutorEmail(user != null ? user.getEmail() : "vecino@alertavial.cl");
        alerta.setTimestamp(System.currentTimeMillis());
        return alerta;
    }

    private void validarYVerificarDuplicados() {
        AlertaVial alerta = construirObjetoAlerta();
        if (alerta == null) return;

        pbGuardar.setVisibility(View.VISIBLE);
        db.collection("alertas_viales")
                .whereEqualTo("categoria", alerta.getCategoria())
                .get()
                .addOnSuccessListener(query -> {
                    boolean existeDuplicado = false;
                    float[] distancia = new float[1];
                    for (DocumentSnapshot doc : query.getDocuments()) {
                        Double latDoc = doc.getDouble("latitud");
                        Double lonDoc = doc.getDouble("longitud");
                        if (latDoc != null && lonDoc != null) {
                            Location.distanceBetween(latitud, longitud, latDoc, lonDoc, distancia);
                            if (distancia[0] < 20.0f) {
                                existeDuplicado = true;
                                break;
                            }
                        }
                    }

                    if (existeDuplicado) {
                        pbGuardar.setVisibility(View.GONE);
                        new AlertDialog.Builder(this)
                                .setTitle("Posible alerta duplicada")
                                .setMessage("Ya existe un reporte de '" + alerta.getCategoria() + "' a menos de 20 metros. ¿Deseas publicarlo de todas formas?")
                                .setPositiveButton("Sí, publicar", (d, w) -> publicarEnFirestore(alerta))
                                .setNegativeButton("Cancelar", null)
                                .show();
                    } else {
                        publicarEnFirestore(alerta);
                    }
                })
                .addOnFailureListener(e -> publicarEnFirestore(alerta));
    }

    private void publicarEnFirestore(AlertaVial alerta) {
        pbGuardar.setVisibility(View.VISIBLE);
        if (cbGuardarOffline.isChecked()) {
            sqliteHelper.insertarBorrador(alerta);
        }

        db.collection("alertas_viales")
                .add(alerta)
                .addOnSuccessListener(docRef -> {
                    pbGuardar.setVisibility(View.GONE);
                    Toast.makeText(this, "Alerta publicada y enviada a " + comuna, Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    pbGuardar.setVisibility(View.GONE);
                    Toast.makeText(this, "Error de red: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void guardarSoloEnSQLite() {
        AlertaVial alerta = construirObjetoAlerta();
        if (alerta == null) return;

        long id = sqliteHelper.insertarBorrador(alerta);
        if (id > 0) {
            Toast.makeText(this, "Guardado localmente en SQLite (Borrador #" + id + ")", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            cameraLauncher.launch(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
        }
    }
}