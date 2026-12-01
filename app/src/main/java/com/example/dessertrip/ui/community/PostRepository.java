package com.example.dessertrip.ui.community;

import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.collect.core.network.ApiErrorParser;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.RequestBody;

public class PostRepository {

    private final CommunityApi api;
    private final ApiErrorParser parser;
    private final Gson gson;

    public PostRepository(CommunityApi api, ApiErrorParser parser, Gson gson) {
        this.api = api;
        this.parser = parser;
        this.gson = gson;
    }

    private String formatDate(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        if (raw.length() >= 10) {
            return raw.substring(0, 10).replace("-", ".");
        }
        return raw;
    }

    public void getAll(String sort, ApiCallback<List<Post>> callback) {
        parser.enqueue(api.getPosts(sort, 0, 50), new ApiCallback<CommunityApi.PostListResponse>() {
            @Override
            public void onSuccess(CommunityApi.PostListResponse data) {
                List<Post> result = new ArrayList<>();
                if (data != null && data.posts != null) {
                    for (CommunityApi.PostSummaryDto s : data.posts) {
                        String author = (s.author != null && s.author.userName != null) ? s.author.userName : "익명";
                        String text = s.postText != null ? s.postText : "";
                        result.add(new Post(
                                s.postId,
                                s.postCategoryId,
                                s.postTitle,
                                text,
                                author,
                                s.likeCount,
                                s.commentCount,
                                formatDate(s.createdAt)
                        ));
                    }
                }
                callback.onSuccess(result);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void getDetail(int postId, ApiCallback<Post> callback) {
        parser.enqueue(api.getPostDetail(postId), new ApiCallback<CommunityApi.PostDetailDto>() {
            @Override
            public void onSuccess(CommunityApi.PostDetailDto d) {
                if (d == null) {
                    callback.onSuccess(null);
                    return;
                }
                int catId = (d.category != null) ? d.category.id : 1;
                String author = (d.author != null && d.author.userName != null) ? d.author.userName : "익명";
                String text = d.postText != null ? d.postText : "";
                callback.onSuccess(new Post(
                        d.postId,
                        catId,
                        d.postTitle,
                        text,
                        author,
                        d.likeCount,
                        d.commentCount,
                        formatDate(d.createdAt)
                ));
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void add(String title, String content, ApiCallback<Post> callback) {
        RequestBody body = RequestBody.create(
                gson.toJson(new CommunityApi.PostWriteRequest(title, content)),
                MediaType.parse("application/json")
        );
        parser.enqueue(api.createPost(body, Collections.emptyList()), new ApiCallback<CommunityApi.PostDetailDto>() {
            @Override
            public void onSuccess(CommunityApi.PostDetailDto d) {
                callback.onSuccess(null);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void update(int postId, String title, String content, ApiCallback<Post> callback) {
        RequestBody body = RequestBody.create(
                gson.toJson(new CommunityApi.PostWriteRequest(title, content)),
                MediaType.parse("application/json")
        );
        parser.enqueue(api.updatePost(postId, body, Collections.emptyList()), new ApiCallback<CommunityApi.PostDetailDto>() {
            @Override
            public void onSuccess(CommunityApi.PostDetailDto d) {
                callback.onSuccess(null);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void delete(int postId, ApiCallback<Void> callback) {
        parser.enqueue(api.deletePost(postId), callback);
    }
}