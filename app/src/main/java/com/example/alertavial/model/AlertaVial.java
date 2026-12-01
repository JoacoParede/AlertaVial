package com.example.alertavial.model;

import java.io.Serializable;

public class AlertaVial implements Serializable {
    private String id;
    private int idLocal;
    private String titulo;
    private String descripcion;
    private String categoria;
    private float urgencia;
    private String tipoReporte;
    private String imagenBase64;
    private double latitud;
    private double longitud;
    private String comuna;
    private String estadoMunicipal;
    private String autorUid;
    private String autorEmail;
    private long timestamp;

    public AlertaVial() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public int getIdLocal() { return idLocal; }
    public void setIdLocal(int idLocal) { this.idLocal = idLocal; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public float getUrgencia() { return urgencia; }
    public void setUrgencia(float urgencia) { this.urgencia = urgencia; }

    public String getTipoReporte() { return tipoReporte; }
    public void setTipoReporte(String tipoReporte) { this.tipoReporte = tipoReporte; }

    public String getImagenBase64() { return imagenBase64; }
    public void setImagenBase64(String imagenBase64) { this.imagenBase64 = imagenBase64; }

    public double getLatitud() { return latitud; }
    public void setLatitud(double latitud) { this.latitud = latitud; }

    public double getLongitud() { return longitud; }
    public void setLongitud(double longitud) { this.longitud = longitud; }

    public String getComuna() { return comuna; }
    public void setComuna(String comuna) { this.comuna = comuna; }

    public String getEstadoMunicipal() { return estadoMunicipal; }
    public void setEstadoMunicipal(String estadoMunicipal) { this.estadoMunicipal = estadoMunicipal; }

    public String getAutorUid() { return autorUid; }
    public void setAutorUid(String autorUid) { this.autorUid = autorUid; }

    public String getAutorEmail() { return autorEmail; }
    public void setAutorEmail(String autorEmail) { this.autorEmail = autorEmail; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}