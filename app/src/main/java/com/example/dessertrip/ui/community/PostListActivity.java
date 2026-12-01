package com.example.dessertrip.ui.community;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;

import java.util.List;

public class PostListActivity extends AppCompatActivity {

    private PostAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_post_list);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        adapter = new PostAdapter();
        RecyclerView rv = findViewById(R.id.rv_post_list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.tv_write).setOnClickListener(v ->
                startActivity(new Intent(this, PostWriteActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        DessertApplication.container(this).postRepository.getAll("latest", new ApiCallback<List<Post>>() {
            @Override
            public void onSuccess(List<Post> posts) {
                adapter.setPosts(posts);
            }

            @Override
            public void onError(ApiError error) {
                Toast.makeText(PostListActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }
}