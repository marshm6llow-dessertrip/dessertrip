package com.example.dessertrip.ui.friend.data;

import com.google.gson.annotations.SerializedName;

public class StickerRequestCreateResponse {

    @SerializedName("request_id")
    public int requestId;

    @SerializedName("sticker_id")
    public int stickerId;

    @SerializedName("request_receiver_id")
    public int requestReceiverId;

    public String status;

    @SerializedName("created_at")
    public String createdAt;
}