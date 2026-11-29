package com.example.dessertrip.ui.friend.data;

import com.google.gson.annotations.SerializedName;

public class StickerRequestCreateRequest {

    @SerializedName("sticker_id")
    public final int stickerId;

    public StickerRequestCreateRequest(int stickerId) {
        this.stickerId = stickerId;
    }
}