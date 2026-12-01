package com.example.alertavial.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.alertavial.model.AlertaVial;

import java.util.ArrayList;
import java.util.List;

public class AdminSQLiteOpenHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "alertavial_local.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE_BORRADORES = "borradores";

    public AdminSQLiteOpenHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_BORRADORES + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "titulo TEXT NOT NULL, " +
                "descripcion TEXT NOT NULL, " +
                "categoria TEXT, " +
                "urgencia REAL, " +
                "tipoReporte TEXT, " +
                "imagenBase64 TEXT, " +
                "latitud REAL, " +
                "longitud REAL, " +
                "comuna TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_BORRADORES);
        onCreate(db);
    }

    public long insertarBorrador(AlertaVial alerta) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("titulo", alerta.getTitulo());
        values.put("descripcion", alerta.getDescripcion());
        values.put("categoria", alerta.getCategoria());
        values.put("urgencia", alerta.getUrgencia());
        values.put("tipoReporte", alerta.getTipoReporte());
        values.put("imagenBase64", alerta.getImagenBase64());
        values.put("latitud", alerta.getLatitud());
        values.put("longitud", alerta.getLongitud());
        values.put("comuna", alerta.getComuna());
        long id = db.insert(TABLE_BORRADORES, null, values);
        db.close();
        return id;
    }

    public List<AlertaVial> obtenerTodosLosBorradores() {
        List<AlertaVial> lista = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_BORRADORES + " ORDER BY id DESC", null);
        if (cursor.moveToFirst()) {
            do {
                AlertaVial a = new AlertaVial();
                a.setIdLocal(cursor.getInt(0));
                a.setTitulo(cursor.getString(1));
                a.setDescripcion(cursor.getString(2));
                a.setCategoria(cursor.getString(3));
                a.setUrgencia(cursor.getFloat(4));
                a.setTipoReporte(cursor.getString(5));
                a.setImagenBase64(cursor.getString(6));
                a.setLatitud(cursor.getDouble(7));
                a.setLongitud(cursor.getDouble(8));
                a.setComuna(cursor.getString(9));
                a.setEstadoMunicipal("Borrador Offline (SQLite)");
                lista.add(a);
            } while (cursor.moveToNext());
        }
        cursor.close();
        db.close();
        return lista;
    }

    public int actualizarBorrador(AlertaVial alerta) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("titulo", alerta.getTitulo());
        values.put("descripcion", alerta.getDescripcion());
        int filas = db.update(TABLE_BORRADORES, values, "id = ?",
                new String[]{String.valueOf(alerta.getIdLocal())});
        db.close();
        return filas;
    }

    public int eliminarBorrador(int idLocal) {
        SQLiteDatabase db = this.getWritableDatabase();
        int filas = db.delete(TABLE_BORRADORES, "id = ?", new String[]{String.valueOf(idLocal)});
        db.close();
        return filas;
    }
}