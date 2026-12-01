package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class PostUpdateRequest {

    @JsonProperty("post_title")
    private String postTitle;

    @JsonProperty("post_text")
    private String postText;
    @JsonProperty("keep_images")
    private List<String> keepImages;

    private List<String> images;

    public PostUpdateRequest() { }

    public String getPostTitle() { return postTitle; }
    public String getPostText() { return postText; }
    public List<String> getImages() { return images; }
    public List<String> getKeepImages() { return keepImages; }
}