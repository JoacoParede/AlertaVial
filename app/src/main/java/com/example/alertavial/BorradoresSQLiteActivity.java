package com.example.alertavial;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.alertavial.adapter.AlertaAdapter;
import com.example.alertavial.database.AdminSQLiteOpenHelper;
import com.example.alertavial.model.AlertaVial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class BorradoresSQLiteActivity extends AppCompatActivity {

    private AdminSQLiteOpenHelper sqliteHelper;
    private FirebaseFirestore db;
    private final List<AlertaVial> listaBorradores = new ArrayList<>();
    private AlertaAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_borradores_sqlite);

        sqliteHelper = new AdminSQLiteOpenHelper(this);
        db = FirebaseFirestore.getInstance();

        RecyclerView rv = findViewById(R.id.rvBorradoresSQLite);
        rv.setLayoutManager(new LinearLayoutManager(this));

        adapter = new AlertaAdapter(listaBorradores, this::mostrarOpcionesBorrador);
        rv.setAdapter(adapter);

        cargarBorradoresLocales();
    }

    private void cargarBorradoresLocales() {
        listaBorradores.clear();
        listaBorradores.addAll(sqliteHelper.obtenerTodosLosBorradores());
        adapter.notifyDataSetChanged();
    }

    private void mostrarOpcionesBorrador(AlertaVial borrador) {
        String[] opciones = {
                "Subir ahora a la Nube (Firestore)",
                "Editar Borrador (SQLite Update)",
                "Eliminar Borrador (SQLite Delete)"
        };

        new AlertDialog.Builder(this)
                .setTitle(borrador.getTitulo())
                .setItems(opciones, (dialog, which) -> {
                    if (which == 0) {
                        subirAFirestore(borrador);
                    } else if (which == 1) {
                        editarBorradorLocal(borrador);
                    } else if (which == 2) {
                        eliminarBorradorLocal(borrador);
                    }
                })
                .show();
    }

    private void subirAFirestore(AlertaVial borrador) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        borrador.setAutorUid(user != null ? user.getUid() : "anonimo");
        borrador.setAutorEmail(user != null ? user.getEmail() : "vecino@alertavial.cl");
        borrador.setEstadoMunicipal("Notificado a Municipalidad de " + borrador.getComuna());
        borrador.setTimestamp(System.currentTimeMillis());

        db.collection("alertas_viales")
                .add(borrador)
                .addOnSuccessListener(doc -> {
                    sqliteHelper.eliminarBorrador(borrador.getIdLocal());
                    cargarBorradoresLocales();
                    Toast.makeText(this, "Sincronizado con éxito en el mapa", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Sin conexión para subir aún", Toast.LENGTH_SHORT).show());
    }

    private void editarBorradorLocal(AlertaVial borrador) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        EditText etTitulo = new EditText(this);
        etTitulo.setText(borrador.getTitulo());
        layout.addView(etTitulo);

        EditText etDesc = new EditText(this);
        etDesc.setText(borrador.getDescripcion());
        layout.addView(etDesc);

        new AlertDialog.Builder(this)
                .setTitle("Editar Borrador SQLite")
                .setView(layout)
                .setPositiveButton("Actualizar", (d, w) -> {
                    String t = etTitulo.getText().toString().trim();
                    String desc = etDesc.getText().toString().trim();
                    if (!TextUtils.isEmpty(t) && !TextUtils.isEmpty(desc)) {
                        borrador.setTitulo(t);
                        borrador.setDescripcion(desc);
                        sqliteHelper.actualizarBorrador(borrador);
                        cargarBorradoresLocales();
                        Toast.makeText(this, "Borrador actualizado localmente", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void eliminarBorradorLocal(AlertaVial borrador) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar Borrador")
                .setMessage("¿Eliminar '" + borrador.getTitulo() + "' de la base local SQLite?")
                .setPositiveButton("Sí, eliminar", (d, w) -> {
                    sqliteHelper.eliminarBorrador(borrador.getIdLocal());
                    cargarBorradoresLocales();
                    Toast.makeText(this, "Borrador eliminado", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }
}