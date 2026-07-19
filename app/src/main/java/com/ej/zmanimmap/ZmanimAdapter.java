package com.ej.zmanimmap;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.kosherjava.zmanim.util.Zman;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public class ZmanimAdapter extends RecyclerView.Adapter<ZmanimAdapter.ViewHolder> {

    private List<Zman> zmanim;
    private DateTimeFormatter formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault());

    public void submitList(List<Zman> zmanim, ZoneId zoneId) {
        this.zmanim = zmanim;
        this.formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).withZone(zoneId);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_zman, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Zman zman = zmanim.get(position);
        holder.label.setText(zman.getLabel());
        holder.time.setText(zman.getZman() == null ? "XX:XX" : formatter.format(zman.getZman()));
    }

    @Override
    public int getItemCount() {
        return zmanim == null ? 0 : zmanim.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView label;
        final TextView time;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            label = itemView.findViewById(R.id.zman_label);
            time = itemView.findViewById(R.id.zman_time);
        }
    }
}