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
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.alertavial.adapter.AlertaAdapter;
import com.example.alertavial.model.AlertaVial;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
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
    private double latActual = -33.5922;
    private double lonActual = -70.6996;
    private String comunaActual = "San Bernardo";

    private SensorManager sensorManager;
    private Sensor acelerometro;
    private long ultimoShake = 0;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().setUserAgentValue(getPackageName());
        setContentView(R.layout.activity_main);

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

        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(15.5);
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

        btnNuevaAlerta.setOnClickListener(v -> abrirCrearReporte());

        btnBorradores.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, BorradoresSQLiteActivity.class));
        });

        btnSalir.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(MainActivity.this, LoginActivity.class));
            finish();
        });

        solicitarUbicacionGPS();
        escucharAlertasFirestore();
    }

    private void abrirCrearReporte() {
        Intent intent = new Intent(MainActivity.this, CrearReporteActivity.class);
        intent.putExtra("latitud", latActual);
        intent.putExtra("longitud", lonActual);
        intent.putExtra("comuna", comunaActual);
        startActivity(intent);
    }

    private void solicitarUbicacionGPS() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    REQ_LOCATION);
            return;
        }
        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                latActual = location.getLatitude();
                lonActual = location.getLongitude();
                GeoPoint puntoUsuario = new GeoPoint(latActual, lonActual);
                mapView.getController().animateTo(puntoUsuario);
                obtenerComunaEnSegundoPlano(latActual, lonActual);
            } else {
                tvZonaActual.setText("Zona: " + comunaActual + " (GPS por defecto)");
            }
        });
    }

    private void obtenerComunaEnSegundoPlano(double lat, double lon) {
        executor.execute(() -> {
            String nombreComuna = "Santiago";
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
                    mapView.getOverlays().clear();

                    Marker markerYo = new Marker(mapView);
                    markerYo.setPosition(new GeoPoint(latActual, lonActual));
                    markerYo.setTitle("Tu ubicación actual (" + comunaActual + ")");
                    markerYo.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                    mapView.getOverlays().add(markerYo);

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
                    }

                    tvCountTotal.setText(String.valueOf(total));
                    tvCountNotificadas.setText(String.valueOf(notificadas));
                    tvCountReparadas.setText(String.valueOf(reparadas));
                    adapter.notifyDataSetChanged();
                    mapView.invalidate();
                });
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
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapView.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            solicitarUbicacionGPS();
        }
    }
}