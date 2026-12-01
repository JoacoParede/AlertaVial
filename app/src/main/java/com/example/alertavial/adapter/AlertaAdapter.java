package com.example.alertavial.adapter;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.alertavial.R;
import com.example.alertavial.model.AlertaVial;

import java.util.List;

public class AlertaAdapter extends RecyclerView.Adapter<AlertaAdapter.AlertaViewHolder> {

    public interface OnAlertaClickListener {
        void onAlertaClick(AlertaVial alerta);
    }

    private final List<AlertaVial> listaAlertas;
    private final OnAlertaClickListener listener;

    public AlertaAdapter(List<AlertaVial> listaAlertas, OnAlertaClickListener listener) {
        this.listaAlertas = listaAlertas;
        this.listener = listener;
    }

    @NonNull
    @Override
    public AlertaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_alerta, parent, false);
        return new AlertaViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull AlertaViewHolder holder, int position) {
        AlertaVial alerta = listaAlertas.get(position);
        holder.tvTitulo.setText(alerta.getTitulo());
        String comuna = (alerta.getComuna() != null && !alerta.getComuna().isEmpty())
                ? alerta.getComuna() : "Zona GPS";
        holder.tvCategoriaComuna.setText(alerta.getCategoria() + " • " + comuna + " (★" + alerta.getUrgencia() + ")");
        holder.tvEstado.setText(alerta.getEstadoMunicipal());

        if ("Reparado".equalsIgnoreCase(alerta.getEstadoMunicipal())) {
            holder.tvEstado.setTextColor(Color.parseColor("#2E7D32"));
        } else {
            holder.tvEstado.setTextColor(Color.parseColor("#D32F2F"));
        }

        if (alerta.getImagenBase64() != null && !alerta.getImagenBase64().isEmpty()) {
            try {
                byte[] bytes = Base64.decode(alerta.getImagenBase64(), Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                holder.ivFoto.setImageBitmap(bmp);
            } catch (Exception e) {
                holder.ivFoto.setImageResource(android.R.drawable.ic_menu_report_image);
            }
        } else {
            holder.ivFoto.setImageResource(android.R.drawable.ic_dialog_info);
        }

        holder.itemView.setOnClickListener(v -> listener.onAlertaClick(alerta));
    }

    @Override
    public int getItemCount() {
        return listaAlertas.size();
    }

    static class AlertaViewHolder extends RecyclerView.ViewHolder {
        ImageView ivFoto;
        TextView tvTitulo, tvCategoriaComuna, tvEstado;

        public AlertaViewHolder(@NonNull View itemView) {
            super(itemView);
            ivFoto = itemView.findViewById(R.id.ivItemFoto);
            tvTitulo = itemView.findViewById(R.id.tvItemTitulo);
            tvCategoriaComuna = itemView.findViewById(R.id.tvItemCategoriaComuna);
            tvEstado = itemView.findViewById(R.id.tvItemEstado);
        }
    }
}