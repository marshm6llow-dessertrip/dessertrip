package com.example.dessertrip.ui.friend.data;

import com.google.gson.annotations.SerializedName;

public class FriendDeleteResponse {

    @SerializedName("friend_id")
    public int friendId;

    @SerializedName("is_friend")
    public boolean isFriend;

    @SerializedName("friend_count")
    public long friendCount;

    public String message;
}