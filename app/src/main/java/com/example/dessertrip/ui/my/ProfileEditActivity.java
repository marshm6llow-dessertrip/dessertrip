package com.example.dessertrip.ui.my;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.collect.data.ProfileDto;

import java.util.Locale;
import java.util.Map;

/**
 * 프로필 편집 — Figma "프로필 편집". (담당: 배시온)
 * - 사진: 누르면 앨범에서 고르기 / 기본 사진으로
 * - 닉네임: 2~10자, 바꾸면 "중복 확인"을 통과해야 저장 가능 (회원가입과 같은 API)
 * - 한줄소개: 50자, 글자 수 표시
 * - 친구 코드: 보기만 (변경 불가)
 * 저장하면 RESULT_OK 로 닫히고, 마이 화면은 돌아올 때 프로필을 다시 불러온다.
 */
public class ProfileEditActivity extends AppCompatActivity {

    private static final String EXTRA_NAME = "name";
    private static final String EXTRA_DESCRIPTION = "description";
    private static final String EXTRA_FRIEND_CODE = "friend_code";
    private static final String EXTRA_IMAGE_URL = "image_url";
    private static final int MAX_DESCRIPTION = 50;
    private static final int GREEN = 0xFF63775B;   // Figma "사용할 수 있는 닉네임이에요" 색

    /** 마이 화면에서 지금 프로필 값을 넘겨 바로 채운다 */
    public static Intent intent(@NonNull Context context, @NonNull ProfileDto p) {
        return new Intent(context, ProfileEditActivity.class)
                .putExtra(EXTRA_NAME, p.userName)
                .putExtra(EXTRA_DESCRIPTION, p.userDescription)
                .putExtra(EXTRA_FRIEND_CODE, p.userFriendCode)
                .putExtra(EXTRA_IMAGE_URL, p.profileImgUrl);
    }

    private ProfileEditRepository repository;

    private EditText nameInput;
    private TextView nameState;
    private EditText descriptionInput;
    private TextView descriptionCount;
    private ImageView photo;
    private View photoDefault;
    private TextView saveButton;

    private String originalName = "";
    private String originalDescription = "";
    @Nullable private String originalImageUrl;

    @Nullable private Uri newImage;      // 새로 고른 사진
    private boolean removeImage;         // 기본 사진으로 바꾸기
    /** 중복 확인을 통과한 닉네임 (입력이 이 값과 같아야 저장 가능) */
    @Nullable private String checkedName;
    private boolean saving;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri == null) return;
                newImage = uri;
                removeImage = false;
                bindPhoto();
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile_edit);
        repository = new ProfileEditRepository(this);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profile_edit_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        Intent in = getIntent();
        originalName = nonNull(in.getStringExtra(EXTRA_NAME));
        originalDescription = nonNull(in.getStringExtra(EXTRA_DESCRIPTION));
        originalImageUrl = in.getStringExtra(EXTRA_IMAGE_URL);
        if (originalImageUrl != null && originalImageUrl.isEmpty()) originalImageUrl = null;
        String friendCode = nonNull(in.getStringExtra(EXTRA_FRIEND_CODE)).replace("#", "");

        nameInput = findViewById(R.id.et_profile_edit_name);
        nameState = findViewById(R.id.tv_profile_edit_name_state);
        descriptionInput = findViewById(R.id.et_profile_edit_description);
        descriptionCount = findViewById(R.id.tv_profile_edit_description_count);
        photo = findViewById(R.id.iv_profile_edit_photo);
        photoDefault = findViewById(R.id.iv_profile_edit_default);
        saveButton = findViewById(R.id.btn_profile_edit_save);

        ((TextView) findViewById(R.id.tv_profile_edit_friend_code))
                .setText(friendCode.isEmpty() ? "" : "#" + friendCode);

        nameInput.setText(originalName);
        nameInput.setSelection(nameInput.length());
        nameInput.addTextChangedListener(new SimpleWatcher() {
            @Override public void afterTextChanged(Editable s) { bindNameState(); }
        });
        descriptionInput.setText(originalDescription);
        descriptionInput.addTextChangedListener(new SimpleWatcher() {
            @Override public void afterTextChanged(Editable s) { bindDescriptionCount(); }
        });

        findViewById(R.id.btn_profile_edit_back).setOnClickListener(v -> goBack());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { goBack(); }
        });
        findViewById(R.id.profile_edit_photo).setOnClickListener(v -> showPhotoOptions());
        findViewById(R.id.btn_profile_edit_check).setOnClickListener(v -> checkNickname());
        saveButton.setOnClickListener(v -> save());

        bindPhoto();
        bindNameState();
        bindDescriptionCount();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        repository.shutdown();
    }

    // ----- 사진 -----

    private void showPhotoOptions() {
        boolean hasPhoto = newImage != null || (originalImageUrl != null && !removeImage);
        String[] items = hasPhoto ? new String[]{"앨범에서 선택", "기본 사진으로 변경"} : new String[]{"앨범에서 선택"};
        new AlertDialog.Builder(this)
                .setTitle("프로필 사진")
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        photoPicker.launch(new PickVisualMediaRequest.Builder()
                                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
                    } else {
                        newImage = null;
                        removeImage = true;
                        bindPhoto();
                    }
                })
                .show();
    }

    private void bindPhoto() {
        Object source = newImage != null ? newImage : (removeImage ? null : originalImageUrl);
        boolean has = source != null;
        photo.setVisibility(has ? View.VISIBLE : View.GONE);
        photoDefault.setVisibility(has ? View.GONE : View.VISIBLE);
        if (has) Glide.with(this).load(source).centerCrop().into(photo);
        else photo.setImageDrawable(null);
    }

    // ----- 닉네임 -----

    private String name() { return nameInput.getText().toString().trim(); }

    private void bindNameState() {
        String name = name();
        if (name.equals(originalName)) {
            setNameState("지금 사용 중인 닉네임이에요.", R.color.text_secondary);
        } else if (name.length() < 2 || name.length() > 10) {
            setNameState("닉네임은 2~10자로 정해 주세요.", R.color.primary);
        } else if (name.equals(checkedName)) {
            setNameStateColor("사용할 수 있는 닉네임이에요.", GREEN);
        } else {
            setNameState("닉네임을 바꾸면 중복 확인을 해 주세요.", R.color.text_secondary);
        }
    }

    private void checkNickname() {
        final String name = name();
        hideKeyboard();
        if (name.equals(originalName)) {
            setNameState("지금 사용 중인 닉네임이에요.", R.color.text_secondary);
            return;
        }
        if (name.length() < 2 || name.length() > 10) {
            setNameState("닉네임은 2~10자로 정해 주세요.", R.color.primary);
            return;
        }
        setNameState("확인하는 중…", R.color.text_secondary);
        repository.checkNickname(name, new ApiCallback<ProfileEditRepository.Available>() {
            @Override public void onSuccess(ProfileEditRepository.Available data) {
                if (isFinishing() || !name.equals(name())) return;   // 그사이 입력이 바뀜
                if (data != null && data.available) {
                    checkedName = name;
                    setNameStateColor("사용할 수 있는 닉네임이에요.", GREEN);
                } else {
                    checkedName = null;
                    setNameState("이미 사용 중인 닉네임이에요.", R.color.primary);
                }
            }

            @Override public void onError(ApiError error) {
                if (isFinishing()) return;
                checkedName = null;
                setNameState(fieldMessage(error, "user_name", "확인하지 못했어요. 잠시 후 다시 시도해 주세요."),
                        R.color.primary);
            }
        });
    }

    private void setNameState(String text, int colorRes) {
        setNameStateColor(text, ContextCompat.getColor(this, colorRes));
    }

    private void setNameStateColor(String text, int color) {
        nameState.setText(text);
        nameState.setTextColor(color);
    }

    // ----- 한줄소개 -----

    private String description() { return descriptionInput.getText().toString().trim(); }

    private void bindDescriptionCount() {
        int n = descriptionInput.getText().toString().codePointCount(0, descriptionInput.length());
        descriptionCount.setText(String.format(Locale.KOREA, "%d / %d", n, MAX_DESCRIPTION));
        descriptionCount.setTextColor(ContextCompat.getColor(this,
                n > MAX_DESCRIPTION ? R.color.primary : R.color.text_secondary));
    }

    // ----- 저장 -----

    private boolean hasChanges() {
        return !name().equals(originalName) || !description().equals(originalDescription)
                || newImage != null || (removeImage && originalImageUrl != null);
    }

    private void save() {
        if (saving) return;
        hideKeyboard();
        if (!hasChanges()) {
            finish();
            return;
        }
        String name = name();
        if (!name.equals(originalName)) {
            if (name.length() < 2 || name.length() > 10) {
                setNameState("닉네임은 2~10자로 정해 주세요.", R.color.primary);
                nameInput.requestFocus();
                return;
            }
            if (!name.equals(checkedName)) {
                setNameState("닉네임 중복 확인을 먼저 해 주세요.", R.color.primary);
                return;
            }
        }
        String description = description();
        if (description.codePointCount(0, description.length()) > MAX_DESCRIPTION) {
            Toast.makeText(this, "한줄소개는 50자 이내로 써 주세요.", Toast.LENGTH_SHORT).show();
            descriptionInput.requestFocus();
            return;
        }

        setSaving(true);
        repository.save(name, description, newImage, removeImage, new ApiCallback<ProfileDto>() {
            @Override public void onSuccess(ProfileDto data) {
                if (isFinishing()) return;
                setSaving(false);
                Toast.makeText(ProfileEditActivity.this, "프로필을 저장했어요.", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override public void onError(ApiError error) {
                if (isFinishing()) return;
                setSaving(false);
                String nameError = fieldMessage(error, "user_name", null);
                if (nameError != null) {
                    checkedName = null;
                    setNameState(nameError, R.color.primary);
                    return;
                }
                Toast.makeText(ProfileEditActivity.this,
                        error.userMessage == null ? "저장하지 못했어요. 잠시 후 다시 시도해 주세요." : error.userMessage,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setSaving(boolean on) {
        saving = on;
        saveButton.setEnabled(!on);
        saveButton.setText(on ? "저장하는 중…" : "변경 사항 저장하기");
    }

    private void goBack() {
        if (saving) return;
        if (!hasChanges()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("편집을 그만둘까요?")
                .setMessage("바꾼 내용은 저장되지 않아요.")
                .setNegativeButton("계속 편집", null)
                .setPositiveButton("나가기", (d, w) -> finish())
                .show();
    }

    // ----- 도우미 -----

    @Nullable
    private static String fieldMessage(ApiError error, String field, @Nullable String fallback) {
        Map<String, String> fields = error.fieldErrors;
        if (fields != null && fields.get(field) != null) return fields.get(field);
        return fallback;
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus == null) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    private static String nonNull(@Nullable String s) { return s == null ? "" : s; }

    private abstract static class SimpleWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
    }
}
