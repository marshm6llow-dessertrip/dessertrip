package com.example.dessertrip.ui.community;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;

public class PostDetailActivity extends AppCompatActivity {

    public static final int CATEGORY_FREE = 1;   // 자유게시글
    public static final int CATEGORY_NOTE = 2;   // 테이스팅 노트 공유글

    private int postId;
    private int categoryId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        postId = getIntent().getIntExtra("post_id", -1);
        categoryId = getIntent().getIntExtra("post_category_id", CATEGORY_FREE);

        if (categoryId == CATEGORY_NOTE) {
            setContentView(R.layout.activity_post_tasting_note_detail);
        } else {
            setContentView(R.layout.activity_post_detail);
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.tv_menu).setOnClickListener(this::showMenu);
        View btnStore = findViewById(R.id.tv_store_info);
        if (btnStore != null) {
            btnStore.setOnClickListener(v ->
                    Toast.makeText(this, "가게 상세 화면 준비 중입니다", Toast.LENGTH_SHORT).show());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (postId == -1) return;

        DessertApplication.container(this).postRepository.getDetail(postId, new ApiCallback<Post>() {
            @Override
            public void onSuccess(Post post) {
                if (post == null) {
                    finish();
                    return;
                }
                // 자유게시글용 ID
                setTextIfExists(R.id.tv_post_title, post.getPost_title());
                setTextIfExists(R.id.tv_post_content, post.getPost_content());

                // 테이스팅 노트 공유글용 ID
                setTextIfExists(R.id.tv_dessert_name, post.getPost_title());
                setTextIfExists(R.id.tv_tasting_review, post.getPost_content());

                // 공통 영역
                setTextIfExists(R.id.tv_author_nickname, post.getAuthor_name());
                setTextIfExists(R.id.tv_post_date, post.getCreated_at());
                setTextIfExists(R.id.tv_like_count, String.valueOf(post.getLike_count()));
                setTextIfExists(R.id.tv_comment_count, String.valueOf(post.getComment_count()));
            }

            @Override
            public void onError(ApiError error) {
                Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setTextIfExists(int viewId, String text) {
        TextView tv = findViewById(viewId);
        if (tv != null) {
            tv.setText(text != null ? text : "");
        }
    }

    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "게시물 수정");
        popup.getMenu().add(0, 2, 1, "게시물 삭제");
        popup.setOnMenuItemClickListener(item -> {
            if (categoryId == CATEGORY_NOTE) {
                showNoteGuideDialog();
            } else if (postId == -1) {
                Toast.makeText(this, "확인용 화면이라 수정·삭제할 수 없어요", Toast.LENGTH_SHORT).show();
            } else if (item.getItemId() == 1) {
                Intent intent = new Intent(this, PostWriteActivity.class);
                intent.putExtra("post_id", postId);
                startActivity(intent);
            } else {
                showDeleteDialog();
            }
            return true;
        });
        popup.show();
    }

    private void showDeleteDialog() {
        new AlertDialog.Builder(this)
                .setMessage("게시물을 삭제 하시겠습니까?")
                .setNegativeButton("취소", null)
                .setPositiveButton("확인", (d, w) -> {
                    DessertApplication.container(this).postRepository.delete(postId, new ApiCallback<Void>() {
                        @Override
                        public void onSuccess(Void ignored) {
                            Toast.makeText(PostDetailActivity.this, "게시글을 삭제했어요", Toast.LENGTH_SHORT).show();
                            finish();
                        }

                        @Override
                        public void onError(ApiError error) {
                            Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void showNoteGuideDialog() {
        new AlertDialog.Builder(this)
                .setMessage("테이스팅 노트로 작성한 글은 도감에서 수정/삭제할 수 있어요.")
                .setNegativeButton("확인", null)
                .setPositiveButton("도감으로 이동", (d, w) -> {
                    // TODO: 도감 화면 연결 후 이동 코드 추가
                })
                .show();
    }
}