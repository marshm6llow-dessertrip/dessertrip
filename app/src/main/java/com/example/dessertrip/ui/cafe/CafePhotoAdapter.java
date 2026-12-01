package com.example.dessertrip.ui.cafe;

import android.net.Uri;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.dessertrip.R;

import java.util.ArrayList;
import java.util.List;

/**
 * 카페 상세 시트 상단 사진 (옆으로 넘기기)
 * - 우리 앱 사진(drawable 리소스) 또는 구글 사진(이미지 주소)을 보여준다.
 * - 사진이 없으면 빈 칸 하나를 보여준다.
 */
public class CafePhotoAdapter extends RecyclerView.Adapter<CafePhotoAdapter.PhotoViewHolder> {

    // Integer(drawable 리소스, 0 = 빈 칸) 또는 Uri(구글 사진)
    private final List<Object> photos = new ArrayList<>();

    /** 우리 앱 사진 (drawable 리소스) */
    public void submit(List<Integer> photoResIds) {
        photos.clear();
        if (photoResIds != null) photos.addAll(photoResIds);
        if (photos.isEmpty()) photos.add(0);
        notifyDataSetChanged();
    }

    /** 구글 사진 (이미지 주소) */
    public void submitUris(List<Uri> uris) {
        photos.clear();
        if (uris != null) photos.addAll(uris);
        if (photos.isEmpty()) photos.add(0);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PhotoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ImageView view = (ImageView) LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_cafe_photo, parent, false);
        return new PhotoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PhotoViewHolder holder, int position) {
        Object photo = photos.get(position);
        if (photo instanceof Uri) {
            Glide.with(holder.image).load((Uri) photo).centerCrop().into(holder.image);
            return;
        }
        Glide.with(holder.image).clear(holder.image);
        int res = (Integer) photo;
        if (res != 0) {
            holder.image.setImageResource(res);
        } else {
            holder.image.setImageDrawable(null);
        }
    }

    @Override
    public int getItemCount() {
        return photos.size();
    }

    static class PhotoViewHolder extends RecyclerView.ViewHolder {
        final ImageView image;

        PhotoViewHolder(@NonNull ImageView itemView) {
            super(itemView);
            image = itemView;
        }
    }
}
