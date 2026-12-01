package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class PostCreateRequest {

    @JsonProperty("post_title")
    private String postTitle;

    @JsonProperty("post_text")
    private String postText;

    private List<String> images;

    public PostCreateRequest() { }

    public String getPostTitle() { return postTitle; }
    public String getPostText() { return postText; }
    public List<String> getImages() { return images; }
}