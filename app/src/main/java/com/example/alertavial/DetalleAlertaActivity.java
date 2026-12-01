package com.example.alertavial;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Base64;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.alertavial.model.AlertaVial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class DetalleAlertaActivity extends AppCompatActivity {

    private AlertaVial alerta;
    private FirebaseFirestore db;
    private MediaPlayer mediaPlayer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detalle_alerta);

        db = FirebaseFirestore.getInstance();
        alerta = (AlertaVial) getIntent().getSerializableExtra("alerta");
        if (alerta == null) {
            finish();
            return;
        }

        ImageView ivFoto = findViewById(R.id.ivDetalleFoto);
        TextView tvEstado = findViewById(R.id.tvDetalleEstado);
        TextView tvTitulo = findViewById(R.id.tvDetalleTitulo);
        TextView tvMeta = findViewById(R.id.tvDetalleMeta);
        RatingBar rbUrgencia = findViewById(R.id.rbDetalleUrgencia);
        TextView tvDesc = findViewById(R.id.tvDetalleDescripcion);

        tvEstado.setText(alerta.getEstadoMunicipal());
        tvTitulo.setText(alerta.getTitulo());
        tvMeta.setText(alerta.getCategoria() + " • Comuna: " + alerta.getComuna() + "\nReportado por: " + alerta.getAutorEmail());
        rbUrgencia.setRating(alerta.getUrgencia());
        tvDesc.setText(alerta.getDescripcion());

        Animation pulso = AnimationUtils.loadAnimation(this, R.anim.pulso);
        tvEstado.startAnimation(pulso);

        if (alerta.getImagenBase64() != null && !alerta.getImagenBase64().isEmpty()) {
            byte[] bytes = Base64.decode(alerta.getImagenBase64(), Base64.DEFAULT);
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            ivFoto.setImageBitmap(bmp);
        }

        findViewById(R.id.btnReproducirSonido).setOnClickListener(v -> {
            if (mediaPlayer != null) {
                mediaPlayer.release();
            }
            mediaPlayer = MediaPlayer.create(this, R.raw.alerta_sonido);
            if (mediaPlayer != null) {
                mediaPlayer.start();
            }
        });

        findViewById(R.id.btnEnviarCorreoMuni).setOnClickListener(v -> {
            String correoMuni = obtenerCorreoMunicipal(alerta.getComuna());
            String asunto = "Reporte Infraestructura Vial [" + alerta.getComuna() + "]: " + alerta.getTitulo();
            String cuerpo = "Estimados Municipalidad de " + alerta.getComuna() + ",\n\n" +
                    "Se reporta el siguiente problema estructural en la vía pública:\n" +
                    "- Categoría: " + alerta.getCategoria() + "\n" +
                    "- Urgencia: " + alerta.getUrgencia() + "/5\n" +
                    "- Descripción: " + alerta.getDescripcion() + "\n" +
                    "- Coordenadas GPS: " + alerta.getLatitud() + ", " + alerta.getLongitud() + "\n" +
                    "- Mapa: https://maps.google.com/?q=" + alerta.getLatitud() + "," + alerta.getLongitud();

            Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
            emailIntent.setData(Uri.parse("mailto:" + correoMuni));
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, asunto);
            emailIntent.putExtra(Intent.EXTRA_TEXT, cuerpo);
            startActivity(Intent.createChooser(emailIntent, "Enviar correo a municipalidad..."));
        });

        findViewById(R.id.btnLlamarMuni).setOnClickListener(v -> {
            String fono = obtenerFonoMunicipal(alerta.getComuna());
            Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + fono));
            startActivity(dialIntent);
        });

        findViewById(R.id.btnAbrirMapaExterno).setOnClickListener(v -> {
            Uri geoUri = Uri.parse("geo:" + alerta.getLatitud() + "," + alerta.getLongitud() +
                    "?q=" + alerta.getLatitud() + "," + alerta.getLongitud() + "(" + Uri.encode(alerta.getTitulo()) + ")");
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, geoUri);
            startActivity(mapIntent);
        });

        findViewById(R.id.btnCompartirAlerta).setOnClickListener(v -> {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, "AlertaVial en " + alerta.getComuna() + ": " +
                    alerta.getTitulo() + " - " + alerta.getDescripcion());
            startActivity(Intent.createChooser(shareIntent, "Compartir alerta vecinal"));
        });

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        LinearLayout layoutAutor = findViewById(R.id.layoutAccionesAutor);
        if (user != null && user.getUid().equals(alerta.getAutorUid())) {
            layoutAutor.setVisibility(View.VISIBLE);
        }

        findViewById(R.id.btnEditarAlerta).setOnClickListener(v -> mostrarDialogoEditar(tvDesc, tvEstado));
        findViewById(R.id.btnEliminarAlerta).setOnClickListener(v -> confirmarEliminacion());
    }

    private String obtenerCorreoMunicipal(String comuna) {
        if (comuna == null) return "obras@municipalidad.cl";
        String c = comuna.toLowerCase();
        if (c.contains("bernardo")) return "obras@sanbernardo.cl";
        if (c.contains("santiago")) return "atencion@munistgo.cl";
        if (c.contains("maip")) return "emergencias@maipu.cl";
        return "emergencias@" + c.replaceAll("\\s+", "") + ".cl";
    }

    private String obtenerFonoMunicipal(String comuna) {
        if (comuna != null && comuna.toLowerCase().contains("bernardo")) return "229270000";
        return "1402";
    }

    private void mostrarDialogoEditar(TextView tvDesc, TextView tvEstado) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        EditText etNuevaDesc = new EditText(this);
        etNuevaDesc.setText(alerta.getDescripcion());
        layout.addView(etNuevaDesc);

        CheckBox cbReparado = new CheckBox(this);
        cbReparado.setText("Marcar problema como Reparado");
        cbReparado.setChecked("Reparado".equalsIgnoreCase(alerta.getEstadoMunicipal()));
        layout.addView(cbReparado);

        new AlertDialog.Builder(this)
                .setTitle("Actualizar Reporte")
                .setView(layout)
                .setPositiveButton("Guardar Cambios", (dialog, which) -> {
                    String descActualizada = etNuevaDesc.getText().toString().trim();
                    if (TextUtils.isEmpty(descActualizada)) return;

                    String nuevoEstado = cbReparado.isChecked()
                            ? "Reparado"
                            : "Notificado a Municipalidad de " + alerta.getComuna();

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("descripcion", descActualizada);
                    updates.put("estadoMunicipal", nuevoEstado);

                    db.collection("alertas_viales").document(alerta.getId())
                            .update(updates)
                            .addOnSuccessListener(unused -> {
                                alerta.setDescripcion(descActualizada);
                                alerta.setEstadoMunicipal(nuevoEstado);
                                tvDesc.setText(descActualizada);
                                tvEstado.setText(nuevoEstado);
                                Toast.makeText(this, "Reporte actualizado en Firestore", Toast.LENGTH_SHORT).show();
                            });
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void confirmarEliminacion() {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar Alerta")
                .setMessage("¿Estás seguro de eliminar este reporte del mapa? Esta acción no se puede deshacer.")
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    db.collection("alertas_viales").document(alerta.getId())
                            .delete()
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, "Reporte eliminado", Toast.LENGTH_SHORT).show();
                                finish();
                            });
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}