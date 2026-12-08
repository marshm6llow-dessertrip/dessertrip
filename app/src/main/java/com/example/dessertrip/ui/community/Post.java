package com.example.dessertrip.ui.community;

import java.util.Collections;
import java.util.List;

public class Post {
    private final int post_id;
    private final int post_category_id;   // 1=자유글, 2=테이스팅 노트
    private String post_title;
    private String post_content;
    private final String author_name;
    private String cafe_name;
    private String dessert_name;
    private String dessert_category_name;
    private String cafe_address;
    private Double cafe_latitude;
    private Double cafe_longitude;
    private String visit_date;
    private int like_count;
    private int comment_count;
    private final String created_at;
    private boolean is_liked;
    private boolean is_bookmarked;
    private Double rating;
    private List<String> images;

    public Post(int post_id, int post_category_id, String post_title, String post_content,
                String author_name, int like_count, int comment_count, String created_at) {
        this(post_id, post_category_id, post_title, post_content, author_name,
                like_count, comment_count, created_at, false, false, null, Collections.emptyList());
    }

    public Post(int post_id, int post_category_id, String post_title, String post_content,
                String author_name, int like_count, int comment_count, String created_at,
                boolean is_liked, boolean is_bookmarked, Double rating, List<String> images) {
        this.post_id = post_id;
        this.post_category_id = post_category_id;
        this.post_title = post_title;
        this.post_content = post_content;
        this.author_name = author_name;
        this.like_count = like_count;
        this.comment_count = comment_count;
        this.created_at = created_at;
        this.is_liked = is_liked;
        this.is_bookmarked = is_bookmarked;
        this.rating = rating;
        this.images = images != null ? images : Collections.emptyList();
    }
    private int author_id;

    public int getAuthor_id() { return author_id; }
    public void setAuthor_id(int author_id) { this.author_id = author_id; }
    public int getPost_id() { return post_id; }
    public int getPost_category_id() { return post_category_id; }
    public String getPost_title() { return post_title; }
    public String getPost_content() { return post_content; }
    public String getAuthor_name() { return author_name; }
    public int getLike_count() { return like_count; }
    public int getComment_count() { return comment_count; }
    public String getCreated_at() { return created_at; }
    public boolean isIs_liked() { return is_liked; }
    public boolean isIs_bookmarked() { return is_bookmarked; }
    public Double getRating() { return rating; }
    public List<String> getImages() { return images; }
    public String getCafe_name() { return cafe_name; }
    public void setCafe_name(String cafe_name) { this.cafe_name = cafe_name; }

    public String getDessert_name() { return dessert_name; }
    public void setDessert_name(String dessert_name) { this.dessert_name = dessert_name; }

    public String getDessert_category_name() { return dessert_category_name; }
    public void setDessert_category_name(String dessert_category_name) { this.dessert_category_name = dessert_category_name; }

    public String getCafe_address() { return cafe_address; }
    public void setCafe_address(String cafe_address) { this.cafe_address = cafe_address; }

    public Double getCafe_latitude() { return cafe_latitude; }
    public void setCafe_latitude(Double cafe_latitude) { this.cafe_latitude = cafe_latitude; }

    public Double getCafe_longitude() { return cafe_longitude; }
    public void setCafe_longitude(Double cafe_longitude) { this.cafe_longitude = cafe_longitude; }
    public String getVisit_date() { return visit_date; }
    public void setVisit_date(String visit_date) { this.visit_date = visit_date; }
    public void setPost_title(String t) { this.post_title = t; }
    public void setPost_content(String c) { this.post_content = c; }
    public void setLike_count(int count) { this.like_count = count; }
    public void setComment_count(int count) { this.comment_count = count; }
    public void setIs_liked(boolean liked) { this.is_liked = liked; }
    public void setIs_bookmarked(boolean bookmarked) { this.is_bookmarked = bookmarked; }
}