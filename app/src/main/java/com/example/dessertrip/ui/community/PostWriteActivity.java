package com.example.dessertrip.ui.community;

import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

public class PostWriteActivity extends AppCompatActivity {

    private int editPostId = -1;
    private int editCategoryId = 1;
    private EditText etTitle;
    private EditText etContent;
    private TextView tvSubmit;
    private Uri selectedImageUri;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    showSelectedPreview(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_post_write);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        editPostId = getIntent().getIntExtra("post_id", -1);
        etTitle = findViewById(R.id.et_title);
        etContent = findViewById(R.id.et_content);
        TextView tvWriteTitle = findViewById(R.id.tv_write_title);
        tvSubmit = findViewById(R.id.tv_submit);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());

        LinearLayout btnAddPhoto = findViewById(R.id.btn_add_photo);
        if (btnAddPhoto != null) {
            btnAddPhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        }

        if (editPostId != -1) {
            tvWriteTitle.setText("게시물 수정");
            tvSubmit.setText("수정하기");
            DessertApplication.container(this).postRepository.getDetail(editPostId, new ApiCallback<Post>() {
                @Override
                public void onSuccess(Post post) {
                    if (post != null) {
                        editCategoryId = post.getPost_category_id();
                        etTitle.setText(post.getPost_title());
                        etContent.setText(post.getPost_content());
                    }
                }

                @Override
                public void onError(ApiError error) {
                    Toast.makeText(PostWriteActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                }
            });
        }

        tvSubmit.setOnClickListener(v -> submitPost());
    }

    private void showSelectedPreview(Uri uri) {
        LinearLayout btnAddPhoto = findViewById(R.id.btn_add_photo);
        if (btnAddPhoto == null) return;
        btnAddPhoto.removeAllViews();

        ImageView preview = new ImageView(this);
        preview.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
        ));
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Glide.with(this).load(uri).into(preview);
        btnAddPhoto.addView(preview);
    }

    private List<MultipartBody.Part> buildPhotoParts() {
        List<MultipartBody.Part> parts = new ArrayList<>();
        if (selectedImageUri == null) return parts;

        try (InputStream is = getContentResolver().openInputStream(selectedImageUri);
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            if (is == null) return parts;
            byte[] data = new byte[8192];
            int nRead;
            while ((nRead = is.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            String mimeType = getContentResolver().getType(selectedImageUri);
            if (mimeType == null) mimeType = "image/jpeg";
            RequestBody reqFile = RequestBody.create(buffer.toByteArray(), MediaType.parse(mimeType));
            parts.add(MultipartBody.Part.createFormData("photos", "upload.jpg", reqFile));
        } catch (Exception e) {
            Toast.makeText(this, "사진 파일을 읽지 못했어요", Toast.LENGTH_SHORT).show();
        }
        return parts;
    }

    private void submitPost() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString().trim();
        if (title.isEmpty()) {
            Toast.makeText(this, "제목을 입력해 주세요", Toast.LENGTH_SHORT).show();
            return;
        }
        if (content.isEmpty()) {
            Toast.makeText(this, "내용을 입력해 주세요", Toast.LENGTH_SHORT).show();
            return;
        }

        tvSubmit.setEnabled(false);
        PostRepository repo = DessertApplication.container(this).postRepository;
        List<MultipartBody.Part> photoParts = buildPhotoParts();

        if (editPostId == -1) {
            repo.addWithPhotos(title, content, photoParts, new ApiCallback<Post>() {
                @Override
                public void onSuccess(Post ignored) {
                    Toast.makeText(PostWriteActivity.this, "게시글이 등록되었어요", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(ApiError error) {
                    tvSubmit.setEnabled(true);
                    Toast.makeText(PostWriteActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            repo.updateWithPhotos(editPostId, editCategoryId, title, content, photoParts, new ApiCallback<Post>() {
                @Override
                public void onSuccess(Post ignored) {
                    Toast.makeText(PostWriteActivity.this, "게시글이 수정되었어요", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(ApiError error) {
                    tvSubmit.setEnabled(true);
                    Toast.makeText(PostWriteActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }
}