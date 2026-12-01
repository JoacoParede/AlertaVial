package com.example.alertavial;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.alertavial.adapter.AlertaAdapter;
import com.example.alertavial.model.AlertaVial;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private static final int REQ_LOCATION = 1001;

    private MapView mapView;
    private TextView tvZonaActual, tvCountTotal, tvCountNotificadas, tvCountReparadas;
    private RecyclerView rvAlertas;
    private AlertaAdapter adapter;
    private final List<AlertaVial> listaAlertas = new ArrayList<>();

    private FirebaseFirestore db;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private double latActual = -33.5922;
    private double lonActual = -70.6996;
    private String comunaActual = "San Bernardo";
    private boolean primerCentradoGPS = true;

    private SensorManager sensorManager;
    private Sensor acelerometro;
    private long ultimoShake = 0;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Context ctx = getApplicationContext();
        Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue("AlertaVialChile/1.0");

        setContentView(R.layout.activity_main);

        WindowInsetsControllerCompat insetsController =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (insetsController != null) {
            insetsController.setAppearanceLightStatusBars(true);
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootMain), (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        db = FirebaseFirestore.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        tvZonaActual = findViewById(R.id.tvZonaActual);
        tvCountTotal = findViewById(R.id.tvCountTotal);
        tvCountNotificadas = findViewById(R.id.tvCountNotificadas);
        tvCountReparadas = findViewById(R.id.tvCountReparadas);
        mapView = findViewById(R.id.mapViewAlertas);
        rvAlertas = findViewById(R.id.rvAlertas);

        Button btnSalir = findViewById(R.id.btnCerrarSesion);
        Button btnNuevaAlerta = findViewById(R.id.btnNuevaAlerta);
        Button btnBorradores = findViewById(R.id.btnBorradoresOffline);
        FloatingActionButton fabMiUbicacion = findViewById(R.id.fabMiUbicacion);

        XYTileSource esriStreetMap = new XYTileSource(
                "EsriWorldStreetMap",
                0, 19, 256, "",
                new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"}
        ) {
            @Override
            public String getTileURLString(final long pMapTileIndex) {
                return getBaseUrl()
                        + MapTileIndex.getZoom(pMapTileIndex) + "/"
                        + MapTileIndex.getY(pMapTileIndex) + "/"
                        + MapTileIndex.getX(pMapTileIndex);
            }
        };
        mapView.setTileSource(esriStreetMap);
        mapView.setMultiTouchControls(true);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT);
        mapView.getController().setZoom(16.5);
        mapView.getController().setCenter(new GeoPoint(latActual, lonActual));

        rvAlertas.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AlertaAdapter(listaAlertas, alerta -> {
            Intent intent = new Intent(MainActivity.this, DetalleAlertaActivity.class);
            intent.putExtra("alerta", alerta);
            startActivity(intent);
        });
        rvAlertas.setAdapter(adapter);

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            acelerometro = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                Location loc = locationResult.getLastLocation();
                if (loc != null) {
                    actualizarUbicacionEnMapa(loc.getLatitude(), loc.getLongitude(), primerCentradoGPS);
                    primerCentradoGPS = false;
                }
            }
        };

        fabMiUbicacion.setOnClickListener(v -> {
            primerCentradoGPS = true;
            mapView.getController().setZoom(17.0);
            mapView.getController().animateTo(new GeoPoint(latActual, lonActual));
            forzarLecturaGPS();
            Toast.makeText(this, "Centrando en tu ubicación actual...", Toast.LENGTH_SHORT).show();
        });

        btnNuevaAlerta.setOnClickListener(v -> abrirCrearReporte());

        btnBorradores.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, BorradoresSQLiteActivity.class)));

        btnSalir.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(MainActivity.this, LoginActivity.class));
            finish();
        });

        iniciarGPSAltaPrecision();
        escucharAlertasFirestore();
    }

    private void actualizarUbicacionEnMapa(double nuevaLat, double nuevaLon, boolean centrarCamara) {
        latActual = nuevaLat;
        lonActual = nuevaLon;
        obtenerComunaEnSegundoPlano(latActual, lonActual);
        redibujarMarcadoresMapa();
        if (centrarCamara) {
            mapView.getController().setZoom(17.0);
            mapView.getController().animateTo(new GeoPoint(latActual, lonActual));
        }
    }

    private void iniciarGPSAltaPrecision() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    REQ_LOCATION);
            return;
        }

        forzarLecturaGPS();

        LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000)
                .setMinUpdateIntervalMillis(2000)
                .build();
        fusedLocationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper());
    }

    private void forzarLecturaGPS() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        actualizarUbicacionEnMapa(location.getLatitude(), location.getLongitude(), true);
                        primerCentradoGPS = false;
                    }
                });
    }

    private void abrirCrearReporte() {
        Intent intent = new Intent(MainActivity.this, CrearReporteActivity.class);
        intent.putExtra("latitud", latActual);
        intent.putExtra("longitud", lonActual);
        intent.putExtra("comuna", comunaActual);
        startActivity(intent);
    }

    private void obtenerComunaEnSegundoPlano(double lat, double lon) {
        executor.execute(() -> {
            String nombreComuna = comunaActual;
            try {
                Geocoder geocoder = new Geocoder(MainActivity.this, Locale.getDefault());
                List<Address> direcciones = geocoder.getFromLocation(lat, lon, 1);
                if (direcciones != null && !direcciones.isEmpty()) {
                    Address dir = direcciones.get(0);
                    if (dir.getLocality() != null) {
                        nombreComuna = dir.getLocality();
                    } else if (dir.getSubAdminArea() != null) {
                        nombreComuna = dir.getSubAdminArea();
                    }
                }
            } catch (Exception ignored) {}

            final String comunaFinal = nombreComuna;
            mainHandler.post(() -> {
                comunaActual = comunaFinal;
                tvZonaActual.setText("Zona GPS: " + comunaActual);
            });
        });
    }

    private void escucharAlertasFirestore() {
        db.collection("alertas_viales")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || snapshots == null) return;

                    listaAlertas.clear();
                    int total = 0, notificadas = 0, reparadas = 0;

                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        AlertaVial a = doc.toObject(AlertaVial.class);
                        if (a != null) {
                            a.setId(doc.getId());
                            listaAlertas.add(a);
                            total++;
                            if ("Reparado".equalsIgnoreCase(a.getEstadoMunicipal())) {
                                reparadas++;
                            } else {
                                notificadas++;
                            }
                        }
                    }

                    tvCountTotal.setText(String.valueOf(total));
                    tvCountNotificadas.setText(String.valueOf(notificadas));
                    tvCountReparadas.setText(String.valueOf(reparadas));
                    adapter.notifyDataSetChanged();
                    redibujarMarcadoresMapa();
                });
    }

    private void redibujarMarcadoresMapa() {
        mapView.getOverlays().clear();

        Marker markerYo = new Marker(mapView);
        markerYo.setPosition(new GeoPoint(latActual, lonActual));
        markerYo.setTitle("Tu ubicación actual (" + comunaActual + ")");
        markerYo.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        mapView.getOverlays().add(markerYo);

        for (AlertaVial a : listaAlertas) {
            Marker pinAlerta = new Marker(mapView);
            pinAlerta.setPosition(new GeoPoint(a.getLatitud(), a.getLongitud()));
            pinAlerta.setTitle(a.getTitulo() + " [" + a.getCategoria() + "]");
            pinAlerta.setSnippet("Estado: " + a.getEstadoMunicipal());
            pinAlerta.setOnMarkerClickListener((marker, map) -> {
                marker.showInfoWindow();
                return true;
            });
            mapView.getOverlays().add(pinAlerta);
        }

        mapView.invalidate();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];
            double aceleracion = Math.sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH;
            if (aceleracion > 13.5) {
                long ahora = System.currentTimeMillis();
                if (ahora - ultimoShake > 2500) {
                    ultimoShake = ahora;
                    Toast.makeText(this, "Agitación detectada: Abriendo reporte rápido", Toast.LENGTH_SHORT).show();
                    abrirCrearReporte();
                }
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
        if (sensorManager != null && acelerometro != null) {
            sensorManager.registerListener(this, acelerometro, SensorManager.SENSOR_DELAY_UI);
        }
        iniciarGPSAltaPrecision();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapView.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            primerCentradoGPS = true;
            iniciarGPSAltaPrecision();
        }
    }
}