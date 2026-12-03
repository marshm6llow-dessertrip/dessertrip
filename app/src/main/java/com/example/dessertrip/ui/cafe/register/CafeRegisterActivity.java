package com.example.dessertrip.ui.cafe.register;

import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.net.Uri;
import android.os.Bundle;
import android.telephony.PhoneNumberFormattingTextWatcher;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResult;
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
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.dessertrip.R;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 카페 등록 문의 — Figma "카페 등록 · 기본 정보 / 메뉴 / 운영 정보". (담당: 배시온)
 * 가입은 구분 없이 하고, 사장님은 설정의 "카페 등록 문의"에서 이 양식을 채운다.
 * 한 화면 안에서 3단계를 바꿔 보여주고, 마지막에 메일 앱을 열어 팀 메일로 보낸다 (서버·DB 저장 없음).
 * 팀이 메일을 확인한 뒤 카페를 직접 등록한다.
 */
public class CafeRegisterActivity extends AppCompatActivity {

    private static final int STEP_BASIC = 0;
    private static final int STEP_MENU = 1;
    private static final int STEP_HOURS = 2;
    private static final String[] CATEGORIES = {"케이크", "까눌레", "빵", "기타"};

    private final CafeRegisterDraft draft = new CafeRegisterDraft();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    /** 마지막으로 만든 첨부 사진 (메일 앱을 다시 열 때 재사용) */
    @Nullable private ArrayList<Uri> attachments;

    private int step = STEP_BASIC;
    private boolean submitting;

    // 공통
    private NestedScrollView scroll;
    private TextView[] stepTabs;
    private View[] stepViews;
    private TextView footerHint;
    private TextView nextButton;

    // 1. 기본 정보
    private ImageView photoMain;
    private View photoEmpty;
    private TextView photoBadge;
    private TextView photoAdd;
    private RecyclerView photoList;
    private PhotoAdapter photoAdapter;
    private TextView photoCount;
    private EditText nameInput;
    private EditText introInput;
    private TextView introHelp;
    private EditText addressInput;
    private EditText addressDetailInput;
    private TextView addressHelp;
    private EditText businessInput;
    private boolean settingAddress;   // 주소 검색 결과를 넣는 중 (위치 초기화 안 함)

    // 2. 메뉴
    private LinearLayout menuList;
    private TextView menuFormTitle;
    private ImageView menuPhoto;
    private View menuPhotoEmpty;
    private TextView menuPhotoAction;
    private EditText menuNameInput;
    private final TextView[] categoryChips = new TextView[CATEGORIES.length];
    private EditText menuPriceInput;
    private EditText menuDescInput;
    private CheckBox menuSignature;
    @Nullable private Uri menuPhotoUri;
    @Nullable private String menuCategory;

    // 3. 운영 정보
    private TextView openDaysText;
    private TextView openTimeField;
    private TextView closeTimeField;
    private final TextView[] closedDayChips = new TextView[7];
    private TextView closedHelp;
    private TextView breakNone;
    private TextView breakCustom;
    private View breakTimes;
    private TextView breakStartField;
    private TextView breakEndField;
    private EditText phoneInput;
    private EditText websiteInput;
    private TextView takeoutChip;
    private TextView dineInChip;
    private TextView parkingChip;
    private EditText ownerNameInput;
    private EditText ownerPhoneInput;
    private EditText memoInput;
    private CheckBox consentCheck;

    private final ActivityResultLauncher<PickVisualMediaRequest> cafePhotoPicker =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(CafeRegisterDraft.MAX_PHOTOS),
                    this::onCafePhotosPicked);

    private final ActivityResultLauncher<PickVisualMediaRequest> menuPhotoPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri == null) return;
                menuPhotoUri = uri;
                bindMenuPhoto();
                hideError(R.id.reg_menu_photo_error);
            });

    /** 메일 앱에서 돌아오면 (보냈는지는 앱이 알 수 없어서) 사장님께 확인한다 */
    private final ActivityResultLauncher<Intent> mailLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    (ActivityResult result) -> askMailSent());

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cafe_register);

        View root = findViewById(R.id.register_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        scroll = findViewById(R.id.register_scroll);
        stepTabs = new TextView[]{findViewById(R.id.register_step_1), findViewById(R.id.register_step_2),
                findViewById(R.id.register_step_3)};
        stepViews = new View[]{findViewById(R.id.register_basic), findViewById(R.id.register_menu),
                findViewById(R.id.register_hours)};
        footerHint = findViewById(R.id.register_footer_hint);
        nextButton = findViewById(R.id.btn_register_next);

        findViewById(R.id.btn_register_back).setOnClickListener(v -> goBack());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { goBack(); }
        });
        // 이미 지나온 단계 탭은 눌러서 돌아갈 수 있다
        for (int i = 0; i < stepTabs.length; i++) {
            final int target = i;
            stepTabs[i].setOnClickListener(v -> { if (target < step) showStep(target); });
        }
        nextButton.setOnClickListener(v -> onNext());

        setupBasic();
        setupMenu();
        setupHours();
        showStep(STEP_BASIC);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    // ------------------------------------------------------------------ 단계 이동

    private void showStep(int newStep) {
        step = newStep;
        for (int i = 0; i < stepViews.length; i++) {
            stepViews[i].setVisibility(i == step ? View.VISIBLE : View.GONE);
            boolean on = i == step;
            stepTabs[i].setBackgroundResource(on ? R.drawable.bg_register_step_on : R.drawable.bg_register_step_off);
            stepTabs[i].setTextColor(ContextCompat.getColor(this, on ? R.color.white : R.color.text_secondary));
            stepTabs[i].setTypeface(null, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        if (step == STEP_BASIC) {
            footerHint.setText("* 필수 항목");
            nextButton.setText("다음 · 메뉴 등록");
        } else if (step == STEP_MENU) {
            updateMenuFooter();
            nextButton.setText("다음 · 운영 정보");
        } else {
            footerHint.setText("메일 앱이 열리면 '보내기'까지 눌러야 문의가 접수돼요.");
            nextButton.setText(submitting ? "메일 준비 중…" : "등록 문의 보내기");
        }
        hideKeyboard();
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private void onNext() {
        if (submitting) return;
        if (step == STEP_BASIC) {
            readBasic();
            if (validateBasic()) showStep(STEP_MENU);
        } else if (step == STEP_MENU) {
            // 폼에 쓰다 만 메뉴가 있으면 먼저 담는다
            if (menuFormHasInput() && !addMenuFromForm()) return;
            if (draft.menus.isEmpty()) {
                showError(R.id.reg_menu_list_error, "메뉴를 1개 이상 담아 주세요.");
                return;
            }
            hideError(R.id.reg_menu_list_error);
            showStep(STEP_HOURS);
        } else {
            readHours();
            if (validateHours()) submit();
        }
    }

    private void goBack() {
        if (submitting) return;
        if (step > STEP_BASIC) {
            showStep(step - 1);
            return;
        }
        readBasic();
        if (draft.isEmpty()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("카페 등록 문의를 그만둘까요?")
                .setMessage("지금까지 입력한 내용은 저장되지 않아요.")
                .setNegativeButton("계속 작성", null)
                .setPositiveButton("나가기", (d, w) -> finish())
                .show();
    }

    // ------------------------------------------------------------------ 1. 기본 정보

    private void setupBasic() {
        photoMain = findViewById(R.id.reg_photo_main_image);
        photoEmpty = findViewById(R.id.reg_photo_empty);
        photoBadge = findViewById(R.id.reg_photo_badge);
        photoAdd = findViewById(R.id.reg_photo_add);
        photoCount = findViewById(R.id.reg_photo_count);
        photoList = findViewById(R.id.reg_photo_list);
        nameInput = findViewById(R.id.reg_name);
        introInput = findViewById(R.id.reg_intro);
        introHelp = findViewById(R.id.reg_intro_help);
        addressInput = findViewById(R.id.reg_address);
        addressDetailInput = findViewById(R.id.reg_address_detail);
        addressHelp = findViewById(R.id.reg_address_help);
        businessInput = findViewById(R.id.reg_business);

        View photoFrame = findViewById(R.id.reg_photo_main);
        photoFrame.setClipToOutline(true);
        photoFrame.setOnClickListener(v -> {
            if (draft.photos.isEmpty()) pickCafePhotos();
            else showPhotoActions(0);
        });
        photoAdd.setOnClickListener(v -> pickCafePhotos());

        photoAdapter = new PhotoAdapter();
        photoList.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        photoList.setAdapter(photoAdapter);

        clearErrorOnType(nameInput, R.id.reg_name_error);
        introInput.addTextChangedListener(new SimpleWatcher() {
            @Override public void afterTextChanged(Editable s) {
                hideError(R.id.reg_intro_error);
                introHelp.setText(s.length() == 0 ? "50자 이내로 카페의 매력을 알려주세요."
                        : String.format(Locale.KOREA, "%d / 50자", s.length()));
            }
        });
        // 주소를 직접 고치면 검색으로 정한 위치는 다시 확인해야 한다
        addressInput.addTextChangedListener(new SimpleWatcher() {
            @Override public void afterTextChanged(Editable s) {
                hideError(R.id.reg_address_error);
                if (settingAddress) return;
                if (draft.hasLocation()) {
                    draft.latitude = null;
                    draft.longitude = null;
                    addressHelp.setText("주소를 바꿨어요. 위치도 보내려면 주소 검색을 다시 눌러 주세요.");
                }
            }
        });
        addressInput.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { searchAddress(); return true; }
            return false;
        });
        findViewById(R.id.btn_reg_address_search).setOnClickListener(v -> searchAddress());

        // 사업자등록번호: 숫자만 쳐도 123-45-67890 모양으로
        businessInput.addTextChangedListener(new TextWatcher() {
            private boolean self;
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (self) return;
                hideError(R.id.reg_business_error);
                String formatted = RegisterFormat.businessNumber(s.toString());
                if (!formatted.equals(s.toString())) {
                    self = true;
                    s.replace(0, s.length(), formatted);
                    self = false;
                }
            }
        });
        bindPhotos();
    }

    private void pickCafePhotos() {
        int left = CafeRegisterDraft.MAX_PHOTOS - draft.photos.size();
        if (left <= 0) {
            Toast.makeText(this, "카페 사진은 " + CafeRegisterDraft.MAX_PHOTOS + "장까지 올릴 수 있어요.", Toast.LENGTH_SHORT).show();
            return;
        }
        cafePhotoPicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
    }

    private void onCafePhotosPicked(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        int added = 0;
        for (Uri uri : uris) {
            if (draft.photos.size() >= CafeRegisterDraft.MAX_PHOTOS) break;
            if (!draft.photos.contains(uri)) {
                draft.photos.add(uri);
                added++;
            }
        }
        if (added < uris.size() && draft.photos.size() >= CafeRegisterDraft.MAX_PHOTOS) {
            Toast.makeText(this, "카페 사진은 " + CafeRegisterDraft.MAX_PHOTOS + "장까지만 담았어요.", Toast.LENGTH_SHORT).show();
        }
        hideError(R.id.reg_photo_error);
        bindPhotos();
    }

    private void bindPhotos() {
        boolean has = !draft.photos.isEmpty();
        photoEmpty.setVisibility(has ? View.GONE : View.VISIBLE);
        photoMain.setVisibility(has ? View.VISIBLE : View.GONE);
        photoBadge.setVisibility(has ? View.VISIBLE : View.GONE);
        if (has) Glide.with(this).load(draft.photos.get(0)).centerCrop().into(photoMain);
        photoAdd.setText(has ? "사진 추가  +" : "사진 선택  +");
        photoAdd.setVisibility(draft.photos.size() >= CafeRegisterDraft.MAX_PHOTOS ? View.GONE : View.VISIBLE);
        photoList.setVisibility(draft.photos.size() > 1 ? View.VISIBLE : View.GONE);
        photoAdapter.notifyDataSetChanged();
        photoCount.setText(String.format(Locale.KOREA, "%d / %d장 · JPG, PNG · 장당 최대 10MB%s",
                draft.photos.size(), CafeRegisterDraft.MAX_PHOTOS,
                draft.photos.size() > 1 ? " · 사진을 누르면 대표로 바꿀 수 있어요" : ""));
    }

    /** 사진 눌렀을 때: 대표 사진으로 / 삭제 */
    private void showPhotoActions(int index) {
        List<String> labels = new ArrayList<>();
        if (index > 0) labels.add("대표 사진으로 설정");
        labels.add("삭제");
        new AlertDialog.Builder(this)
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    String picked = labels.get(which);
                    if (picked.equals("삭제")) {
                        draft.photos.remove(index);
                    } else {
                        Uri uri = draft.photos.remove(index);
                        draft.photos.add(0, uri);
                    }
                    bindPhotos();
                })
                .show();
    }

    /** 입력한 주소로 위치(위도·경도)를 찾는다. 결과가 여러 개면 고르게 한다. */
    private void searchAddress() {
        final String query = addressInput.getText().toString().trim();
        if (query.isEmpty()) {
            showError(R.id.reg_address_error, "찾을 주소를 먼저 입력해 주세요.");
            addressInput.requestFocus();
            return;
        }
        if (!Geocoder.isPresent()) {
            showError(R.id.reg_address_error, "이 기기에서는 주소 검색을 쓸 수 없어요. 주소만 적어 주세요.");
            return;
        }
        hideKeyboard();
        addressHelp.setText("주소를 찾는 중…");
        final Geocoder geocoder = new Geocoder(this, Locale.KOREA);
        io.execute(() -> {
            List<Address> found;
            try {
                //noinspection deprecation (API 33 미만도 지원해야 해서 동기 방식 사용, 백그라운드 스레드)
                found = geocoder.getFromLocationName(query, 5);
            } catch (IOException | IllegalArgumentException e) {
                found = null;
            }
            final List<Address> result = found;
            runOnUiThread(() -> onAddressFound(result));
        });
    }

    private void onAddressFound(@Nullable List<Address> found) {
        if (isFinishing() || isDestroyed()) return;
        if (found == null) {
            addressHelp.setText("주소 검색을 누르면 지도 위치도 함께 보내 드려요. (선택)");
            showError(R.id.reg_address_error, "주소를 찾지 못했어요. 주소만 적어 보내셔도 괜찮아요.");
            return;
        }
        if (found.isEmpty()) {
            addressHelp.setText("주소 검색을 누르면 지도 위치도 함께 보내 드려요. (선택)");
            showError(R.id.reg_address_error, "검색 결과가 없어요. 주소만 적어 보내셔도 괜찮아요.");
            return;
        }
        if (found.size() == 1) {
            applyAddress(found.get(0));
            return;
        }
        final String[] labels = new String[found.size()];
        for (int i = 0; i < found.size(); i++) labels[i] = RegisterFormat.cleanAddress(found.get(i).getAddressLine(0));
        addressHelp.setText("주소를 골라 주세요.");
        new AlertDialog.Builder(this)
                .setTitle("주소 선택")
                .setItems(labels, (d, which) -> applyAddress(found.get(which)))
                .setOnCancelListener(d -> addressHelp.setText("주소 검색을 누르면 지도 위치도 함께 보내 드려요. (선택)"))
                .show();
    }

    private void applyAddress(Address a) {
        String line = RegisterFormat.cleanAddress(a.getAddressLine(0));
        settingAddress = true;
        addressInput.setText(line);
        addressInput.setSelection(line.length());
        settingAddress = false;
        draft.address = line;
        draft.latitude = a.getLatitude();
        draft.longitude = a.getLongitude();
        hideError(R.id.reg_address_error);
        addressHelp.setText("✓ 위치를 확인했어요. 지도 위치도 함께 보내 드려요.");
    }

    private void readBasic() {
        draft.name = text(nameInput);
        draft.intro = text(introInput);
        draft.address = text(addressInput);
        draft.addressDetail = text(addressDetailInput);
        draft.businessNumber = text(businessInput);
    }

    private boolean validateBasic() {
        View firstBad = null;
        if (draft.photos.isEmpty()) {
            showError(R.id.reg_photo_error, "카페 사진을 1장 이상 올려 주세요.");
            firstBad = photoAdd;
        }
        if (draft.name.isEmpty()) {
            showError(R.id.reg_name_error, "카페 이름을 입력해 주세요.");
            if (firstBad == null) firstBad = nameInput;
        }
        if (draft.intro.isEmpty()) {
            showError(R.id.reg_intro_error, "한줄소개를 입력해 주세요.");
            if (firstBad == null) firstBad = introInput;
        }
        if (draft.address.isEmpty()) {
            showError(R.id.reg_address_error, "카페 주소를 입력해 주세요.");
            if (firstBad == null) firstBad = addressInput;
        }
        if (draft.businessNumber.isEmpty()) {
            showError(R.id.reg_business_error, "사업자등록번호를 입력해 주세요.");
            if (firstBad == null) firstBad = businessInput;
        } else if (!RegisterFormat.isValidBusinessNumber(draft.businessNumber)) {
            showError(R.id.reg_business_error, "올바른 사업자등록번호가 아니에요. 다시 확인해 주세요.");
            if (firstBad == null) firstBad = businessInput;
        }
        if (firstBad != null) scrollTo(firstBad);
        return firstBad == null;
    }

    // ------------------------------------------------------------------ 2. 메뉴

    private void setupMenu() {
        menuList = findViewById(R.id.reg_menu_list);
        menuFormTitle = findViewById(R.id.reg_menu_form_title);
        menuPhoto = findViewById(R.id.reg_menu_photo);
        menuPhotoEmpty = findViewById(R.id.reg_menu_photo_empty);
        menuPhotoAction = findViewById(R.id.reg_menu_photo_action);
        menuNameInput = findViewById(R.id.reg_menu_name);
        menuPriceInput = findViewById(R.id.reg_menu_price);
        menuDescInput = findViewById(R.id.reg_menu_desc);
        menuSignature = findViewById(R.id.reg_menu_signature);

        ((View) menuPhoto.getParent()).setClipToOutline(true);
        findViewById(R.id.reg_menu_photo_card).setOnClickListener(v -> menuPhotoPicker.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));

        LinearLayout chips = findViewById(R.id.reg_menu_categories);
        for (int i = 0; i < CATEGORIES.length; i++) {
            final TextView chip = (TextView) chips.getChildAt(i);
            final String name = CATEGORIES[i];
            categoryChips[i] = chip;
            chip.setOnClickListener(v -> {
                menuCategory = name;
                bindCategoryChips();
                hideError(R.id.reg_menu_category_error);
            });
        }

        clearErrorOnType(menuNameInput, R.id.reg_menu_name_error);
        // 가격: 8500 → 8,500
        menuPriceInput.addTextChangedListener(new TextWatcher() {
            private boolean self;
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (self) return;
                hideError(R.id.reg_menu_price_error);
                int won = RegisterFormat.parsePrice(s.toString());
                String formatted = won < 0 ? RegisterFormat.digits(s.toString()) : RegisterFormat.price(won);
                if (!formatted.equals(s.toString())) {
                    self = true;
                    s.replace(0, s.length(), formatted);
                    self = false;
                }
            }
        });
        findViewById(R.id.btn_reg_menu_add).setOnClickListener(v -> {
            if (addMenuFromForm()) scrollTo(menuList);
        });
        bindMenuPhoto();
        bindCategoryChips();
        bindMenuList();
    }

    private void bindMenuPhoto() {
        boolean has = menuPhotoUri != null;
        menuPhoto.setVisibility(has ? View.VISIBLE : View.GONE);
        menuPhotoEmpty.setVisibility(has ? View.GONE : View.VISIBLE);
        menuPhotoAction.setText(has ? "사진 변경  +" : "사진 추가  +");
        if (has) Glide.with(this).load(menuPhotoUri).centerCrop().into(menuPhoto);
        else menuPhoto.setImageDrawable(null);
    }

    private void bindCategoryChips() {
        for (int i = 0; i < CATEGORIES.length; i++) {
            boolean on = CATEGORIES[i].equals(menuCategory);
            categoryChips[i].setSelected(on);
            categoryChips[i].setTypeface(null, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    private boolean menuFormHasInput() {
        return menuPhotoUri != null || !text(menuNameInput).isEmpty() || !text(menuPriceInput).isEmpty()
                || !text(menuDescInput).isEmpty() || menuCategory != null;
    }

    /** 폼의 메뉴를 검사해서 목록에 담는다. 담았으면 폼을 비운다. */
    private boolean addMenuFromForm() {
        if (draft.menus.size() >= CafeRegisterDraft.MAX_MENUS) {
            showError(R.id.reg_menu_list_error, "메뉴는 한 번에 " + CafeRegisterDraft.MAX_MENUS + "개까지 등록할 수 있어요.");
            return false;
        }
        String name = text(menuNameInput);
        int price = RegisterFormat.parsePrice(text(menuPriceInput));
        View firstBad = null;
        if (menuPhotoUri == null) {
            showError(R.id.reg_menu_photo_error, "메뉴 사진을 올려 주세요.");
            firstBad = findViewById(R.id.reg_menu_photo_card);
        }
        if (name.isEmpty()) {
            showError(R.id.reg_menu_name_error, "메뉴 이름을 입력해 주세요.");
            if (firstBad == null) firstBad = menuNameInput;
        }
        if (menuCategory == null) {
            showError(R.id.reg_menu_category_error, "카테고리를 골라 주세요.");
            if (firstBad == null) firstBad = categoryChips[0];
        }
        if (price < 0) {
            showError(R.id.reg_menu_price_error, "가격을 입력해 주세요.");
            if (firstBad == null) firstBad = menuPriceInput;
        }
        if (firstBad != null) {
            scrollTo(firstBad);
            return false;
        }
        // 대표 메뉴는 1개: 체크했거나 아직 대표가 없으면(첫 메뉴) 이 메뉴가 대표
        boolean signature = menuSignature.isChecked() || noSignatureYet();
        if (signature) for (CafeRegisterDraft.Menu m : draft.menus) m.signature = false;
        draft.menus.add(new CafeRegisterDraft.Menu(menuPhotoUri, name, menuCategory, price, text(menuDescInput),
                signature));
        clearMenuForm();
        hideError(R.id.reg_menu_list_error);
        bindMenuList();
        Toast.makeText(this, "'" + name + "' 메뉴를 담았어요.", Toast.LENGTH_SHORT).show();
        return true;
    }

    private boolean noSignatureYet() {
        for (CafeRegisterDraft.Menu m : draft.menus) if (m.signature) return false;
        return true;
    }

    private void clearMenuForm() {
        menuPhotoUri = null;
        menuCategory = null;
        menuNameInput.setText("");
        menuPriceInput.setText("");
        menuDescInput.setText("");
        menuSignature.setChecked(false);
        hideError(R.id.reg_menu_photo_error);
        hideError(R.id.reg_menu_name_error);
        hideError(R.id.reg_menu_category_error);
        hideError(R.id.reg_menu_price_error);
        bindMenuPhoto();
        bindCategoryChips();
        menuNameInput.clearFocus();
        hideKeyboard();
    }

    /** 담은 메뉴 목록 다시 그리기 */
    private void bindMenuList() {
        menuList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < draft.menus.size(); i++) {
            final int index = i;
            final CafeRegisterDraft.Menu m = draft.menus.get(i);
            View row = inflater.inflate(R.layout.item_cafe_register_menu, menuList, false);
            ImageView photo = row.findViewById(R.id.reg_item_menu_photo);
            photo.setClipToOutline(true);
            Glide.with(this).load(m.photo).centerCrop().into(photo);
            ((TextView) row.findViewById(R.id.reg_item_menu_name)).setText(m.name);
            ((TextView) row.findViewById(R.id.reg_item_menu_meta)).setText(
                    m.category + " · " + RegisterFormat.price(m.price) + "원");
            View badge = row.findViewById(R.id.reg_item_menu_signature);
            badge.setSelected(true);   // 칩 배경의 "선택됨" 모양(연분홍 + 빨간 테두리)
            badge.setVisibility(m.signature ? View.VISIBLE : View.GONE);
            row.findViewById(R.id.reg_item_menu_remove).setOnClickListener(v -> confirmRemoveMenu(index));
            row.setOnClickListener(v -> showMenuActions(index));
            menuList.addView(row);
        }
        boolean has = !draft.menus.isEmpty();
        menuList.setVisibility(has ? View.VISIBLE : View.GONE);
        menuFormTitle.setVisibility(has ? View.VISIBLE : View.GONE);
        // 폼 위 여백: 담은 메뉴가 있으면 "새 메뉴" 제목이 대신 띄운다
        ViewGroup.MarginLayoutParams lp =
                (ViewGroup.MarginLayoutParams) findViewById(R.id.reg_menu_photo_card).getLayoutParams();
        lp.topMargin = has ? 0 : dp(20);
        findViewById(R.id.reg_menu_photo_card).setLayoutParams(lp);
        if (step == STEP_MENU) updateMenuFooter();
    }

    private void updateMenuFooter() {
        footerHint.setText(draft.menus.isEmpty()
                ? "메뉴를 1개 이상 담아 주세요 · 사진과 함께 문의 메일에 담겨요."
                : "담은 메뉴 " + draft.menus.size() + "개 · 사진과 함께 문의 메일에 담겨요.");
    }

    private void showMenuActions(final int index) {
        final CafeRegisterDraft.Menu m = draft.menus.get(index);
        final List<String> labels = new ArrayList<>();
        if (!m.signature) labels.add("대표 메뉴로 설정");
        labels.add("수정");
        labels.add("삭제");
        new AlertDialog.Builder(this)
                .setTitle(m.name)
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    String picked = labels.get(which);
                    if (picked.equals("대표 메뉴로 설정")) {
                        for (CafeRegisterDraft.Menu other : draft.menus) other.signature = false;
                        m.signature = true;
                        bindMenuList();
                    } else if (picked.equals("수정")) {
                        editMenu(index);
                    } else {
                        confirmRemoveMenu(index);
                    }
                })
                .show();
    }

    /** 담은 메뉴를 폼으로 다시 꺼낸다 (폼에 쓰던 내용이 있으면 확인) */
    private void editMenu(final int index) {
        Runnable load = () -> {
            CafeRegisterDraft.Menu m = draft.menus.remove(index);
            menuPhotoUri = m.photo;
            menuCategory = m.category;
            menuNameInput.setText(m.name);
            menuPriceInput.setText(String.valueOf(m.price));
            menuDescInput.setText(m.description);
            menuSignature.setChecked(m.signature);
            if (m.signature && !draft.menus.isEmpty() && noSignatureYet()) draft.menus.get(0).signature = true;
            bindMenuPhoto();
            bindCategoryChips();
            bindMenuList();
            scrollTo(menuFormTitle);
        };
        if (!menuFormHasInput()) {
            load.run();
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage("작성 중인 새 메뉴 내용이 지워져요. 이 메뉴를 수정할까요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("수정", (d, w) -> load.run())
                .show();
    }

    private void confirmRemoveMenu(final int index) {
        final CafeRegisterDraft.Menu m = draft.menus.get(index);
        new AlertDialog.Builder(this)
                .setMessage("'" + m.name + "' 메뉴를 뺄까요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("빼기", (d, w) -> {
                    draft.menus.remove(index);
                    // 대표 메뉴를 뺐으면 첫 메뉴를 대표로
                    if (m.signature && !draft.menus.isEmpty()) draft.menus.get(0).signature = true;
                    bindMenuList();
                })
                .show();
    }

    // ------------------------------------------------------------------ 3. 운영 정보

    private void setupHours() {
        openDaysText = findViewById(R.id.reg_open_days);
        openTimeField = findViewById(R.id.reg_open_time);
        closeTimeField = findViewById(R.id.reg_close_time);
        closedHelp = findViewById(R.id.reg_closed_help);
        breakNone = findViewById(R.id.reg_break_none);
        breakCustom = findViewById(R.id.reg_break_custom);
        breakTimes = findViewById(R.id.reg_break_times);
        breakStartField = findViewById(R.id.reg_break_start);
        breakEndField = findViewById(R.id.reg_break_end);
        phoneInput = findViewById(R.id.reg_phone);
        websiteInput = findViewById(R.id.reg_website);
        takeoutChip = findViewById(R.id.reg_takeout);
        dineInChip = findViewById(R.id.reg_dine_in);
        parkingChip = findViewById(R.id.reg_parking);

        openTimeField.setOnClickListener(v -> pickTime(openTimeField, draft.openTime, 12, 0, t -> {
            draft.openTime = t;
            hideError(R.id.reg_hours_error);
        }));
        closeTimeField.setOnClickListener(v -> pickTime(closeTimeField, draft.closeTime, 20, 0, t -> {
            draft.closeTime = t;
            hideError(R.id.reg_hours_error);
        }));
        breakStartField.setOnClickListener(v -> pickTime(breakStartField, draft.breakStart, 15, 0, t -> {
            draft.breakStart = t;
            hideError(R.id.reg_break_error);
        }));
        breakEndField.setOnClickListener(v -> pickTime(breakEndField, draft.breakEnd, 16, 0, t -> {
            draft.breakEnd = t;
            hideError(R.id.reg_break_error);
        }));

        LinearLayout days = findViewById(R.id.reg_closed_days);
        for (int i = 0; i < 7; i++) {
            final int day = i;
            closedDayChips[i] = (TextView) days.getChildAt(i);
            closedDayChips[i].setOnClickListener(v -> {
                draft.closedDays[day] = !draft.closedDays[day];
                bindClosedDays();
            });
        }
        breakNone.setOnClickListener(v -> { draft.hasBreak = false; bindBreak(); });
        breakCustom.setOnClickListener(v -> { draft.hasBreak = true; bindBreak(); });

        phoneInput.addTextChangedListener(new PhoneNumberFormattingTextWatcher("KR"));
        clearErrorOnType(phoneInput, R.id.reg_phone_error);

        bindToggle(takeoutChip, () -> draft.takeout = !draft.takeout, () -> draft.takeout);
        bindToggle(dineInChip, () -> draft.dineIn = !draft.dineIn, () -> draft.dineIn);
        bindToggle(parkingChip, () -> draft.parking = !draft.parking, () -> draft.parking);

        ownerNameInput = findViewById(R.id.reg_owner_name);
        ownerPhoneInput = findViewById(R.id.reg_owner_phone);
        memoInput = findViewById(R.id.reg_owner_memo);
        consentCheck = findViewById(R.id.reg_consent);
        clearErrorOnType(ownerNameInput, R.id.reg_owner_name_error);
        ownerPhoneInput.addTextChangedListener(new PhoneNumberFormattingTextWatcher("KR"));
        clearErrorOnType(ownerPhoneInput, R.id.reg_owner_phone_error);
        consentCheck.setOnCheckedChangeListener((b, checked) -> {
            draft.consent = checked;
            if (checked) hideError(R.id.reg_consent_error);
        });

        bindClosedDays();
        bindBreak();
    }

    private interface TimeListener { void onPicked(String hhmm); }
    private interface Flag { boolean get(); }

    private void pickTime(final TextView field, @Nullable String current, int defHour, int defMinute,
                          final TimeListener listener) {
        int[] t = RegisterFormat.parseTime(current);
        new TimePickerDialog(this, (view, hour, minute) -> {
            String value = RegisterFormat.time(hour, minute);
            field.setText(value);
            listener.onPicked(value);
        }, t == null ? defHour : t[0], t == null ? defMinute : t[1], true).show();
    }

    private void bindToggle(final TextView chip, final Runnable toggle, final Flag flag) {
        chip.setOnClickListener(v -> {
            toggle.run();
            setChip(chip, flag.get());
        });
        setChip(chip, flag.get());
    }

    private void setChip(TextView chip, boolean on) {
        chip.setSelected(on);
        chip.setTypeface(null, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    private void bindClosedDays() {
        List<String> open = new ArrayList<>();
        List<String> closed = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            setChip(closedDayChips[i], draft.closedDays[i]);
            (draft.closedDays[i] ? closed : open).add(CafeRegisterDraft.DAY_NAMES[i]);
        }
        openDaysText.setText(open.isEmpty() ? "영업하는 요일이 없어요" : android.text.TextUtils.join(" · ", open));
        if (closed.isEmpty()) closedHelp.setText("정기 휴무 없이 매일 문을 열어요.");
        else closedHelp.setText("매주 " + android.text.TextUtils.join(", ", closed) + "요일은 쉬어가요.");
    }

    private void bindBreak() {
        setChip(breakNone, !draft.hasBreak);
        setChip(breakCustom, draft.hasBreak);
        breakTimes.setVisibility(draft.hasBreak ? View.VISIBLE : View.GONE);
        if (!draft.hasBreak) hideError(R.id.reg_break_error);
    }

    private void readHours() {
        draft.phone = text(phoneInput);
        draft.website = text(websiteInput);
        draft.ownerName = text(ownerNameInput);
        draft.ownerPhone = text(ownerPhoneInput);
        draft.memo = text(memoInput);
        draft.consent = consentCheck.isChecked();
    }

    private boolean validateHours() {
        View firstBad = null;
        if (draft.openTime == null || draft.closeTime == null) {
            showError(R.id.reg_hours_error, "오픈·마감 시간을 골라 주세요.");
            firstBad = openTimeField;
        } else if (draft.openTime.equals(draft.closeTime)) {
            showError(R.id.reg_hours_error, "오픈과 마감 시간이 같아요.");
            firstBad = openTimeField;
        }
        boolean allClosed = true;
        for (boolean c : draft.closedDays) allClosed &= c;
        if (allClosed) {
            showError(R.id.reg_hours_error, "모든 요일을 휴무로 정할 수는 없어요.");
            if (firstBad == null) firstBad = closedDayChips[0];
        }
        if (draft.hasBreak) {
            if (draft.breakStart == null || draft.breakEnd == null) {
                showError(R.id.reg_break_error, "브레이크 타임 시작과 끝을 골라 주세요.");
                if (firstBad == null) firstBad = breakTimes;
            } else if (draft.breakStart.compareTo(draft.breakEnd) >= 0) {
                showError(R.id.reg_break_error, "브레이크 타임 끝이 시작보다 늦어야 해요.");
                if (firstBad == null) firstBad = breakTimes;
            }
        }
        if (draft.phone.isEmpty()) {
            showError(R.id.reg_phone_error, "매장 전화번호를 입력해 주세요.");
            if (firstBad == null) firstBad = phoneInput;
        } else if (!RegisterFormat.isValidPhone(draft.phone)) {
            showError(R.id.reg_phone_error, "전화번호를 다시 확인해 주세요.");
            if (firstBad == null) firstBad = phoneInput;
        }
        if (draft.ownerName.isEmpty()) {
            showError(R.id.reg_owner_name_error, "사장님 성함을 입력해 주세요.");
            if (firstBad == null) firstBad = ownerNameInput;
        }
        if (!draft.ownerPhone.isEmpty() && !RegisterFormat.isValidPhone(draft.ownerPhone)) {
            showError(R.id.reg_owner_phone_error, "연락처를 다시 확인해 주세요.");
            if (firstBad == null) firstBad = ownerPhoneInput;
        }
        if (!draft.consent) {
            showError(R.id.reg_consent_error, "개인정보 수집·이용에 동의해야 문의를 보낼 수 있어요.");
            if (firstBad == null) firstBad = consentCheck;
        }
        if (firstBad != null) scrollTo(firstBad);
        return firstBad == null;
    }

    // ------------------------------------------------------------------ 메일 보내기

    /** 사진을 줄여 첨부 파일로 만든 뒤 메일 앱을 연다 */
    private void submit() {
        setSubmitting(true);
        io.execute(() -> {
            ArrayList<Uri> prepared;
            try {
                prepared = CafeInquiryMail.prepareAttachments(getApplicationContext(), draft);
            } catch (IOException | RuntimeException e) {
                prepared = null;
            }
            final ArrayList<Uri> result = prepared;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setSubmitting(false);
                if (result == null) {
                    Toast.makeText(this, "사진을 준비하지 못했어요. 사진을 다시 골라 주세요.", Toast.LENGTH_LONG).show();
                    return;
                }
                attachments = result;
                openMailApp();
            });
        });
    }

    private void openMailApp() {
        if (attachments == null) return;
        try {
            // 1) 메일 앱만 바로 열기
            mailLauncher.launch(CafeInquiryMail.buildIntent(this, draft, attachments, true));
        } catch (ActivityNotFoundException e) {
            try {
                // 2) 못 찾으면 공유 앱 고르기 창 (Gmail 등이 목록에 보인다)
                mailLauncher.launch(CafeInquiryMail.buildIntent(this, draft, attachments, false));
            } catch (ActivityNotFoundException e2) {
                // 3) 그래도 없으면 주소와 내용 복사 안내
                showNoMailApp();
            }
        }
    }

    /** 메일 앱에서 돌아왔을 때 */
    private void askMailSent() {
        if (isFinishing() || isDestroyed()) return;
        new AlertDialog.Builder(this)
                .setTitle("문의 메일을 보내셨나요?")
                .setMessage("메일 앱에서 '보내기'까지 누르셨다면 문의가 접수됐어요.\n"
                        + "디저트립 팀이 확인한 뒤 카페를 등록하고 연락드릴게요.")
                .setCancelable(false)
                .setNegativeButton("메일 다시 열기", (d, w) -> openMailApp())
                .setPositiveButton("보냈어요", (d, w) -> {
                    Toast.makeText(this, "문의해 주셔서 감사해요!", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                })
                .show();
    }

    /** 메일 앱이 없는 기기: 팀 주소를 알려주고 내용을 복사할 수 있게 한다 */
    private void showNoMailApp() {
        final String email = getString(R.string.cafe_inquiry_email);
        new AlertDialog.Builder(this)
                .setTitle("메일 앱을 찾을 수 없어요")
                .setMessage("메일 앱을 설치하거나, 작성한 내용을 복사해서 아래 주소로 보내 주세요.\n\n" + email
                        + "\n\n(사진은 직접 첨부해 주세요.)")
                .setNegativeButton("닫기", null)
                .setPositiveButton("내용 복사", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("카페 등록 문의",
                                "받는 사람: " + email + "\n제목: " + CafeInquiryMail.subject(draft)
                                        + "\n\n" + CafeInquiryMail.body(draft)));
                        Toast.makeText(this, "문의 내용을 복사했어요.", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void setSubmitting(boolean on) {
        submitting = on;
        nextButton.setEnabled(!on);
        if (step == STEP_HOURS) nextButton.setText(on ? "메일 준비 중…" : "등록 문의 보내기");
    }

    // ------------------------------------------------------------------ 공통 도우미

    private void showError(int viewId, String message) {
        TextView v = findViewById(viewId);
        v.setText(message);
        v.setVisibility(View.VISIBLE);
    }

    private void hideError(int viewId) {
        View v = findViewById(viewId);
        if (v != null) v.setVisibility(View.GONE);
    }

    private void clearErrorOnType(EditText input, final int errorId) {
        input.addTextChangedListener(new SimpleWatcher() {
            @Override public void afterTextChanged(Editable s) { hideError(errorId); }
        });
    }

    private void scrollTo(final View target) {
        scroll.post(() -> {
            int y = 0;
            View v = target;
            while (v != null && v != scroll) {
                y += v.getTop();
                v = v.getParent() instanceof View ? (View) v.getParent() : null;
            }
            scroll.smoothScrollTo(0, Math.max(0, y - dp(80)));
        });
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus == null) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static String text(EditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private abstract static class SimpleWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
    }

    /** 1단계의 작은 사진 목록 (2장 이상일 때) */
    private final class PhotoAdapter extends RecyclerView.Adapter<PhotoAdapter.Holder> {

        final class Holder extends RecyclerView.ViewHolder {
            final ImageView image;
            final View selected;

            Holder(View v) {
                super(v);
                image = v.findViewById(R.id.reg_thumb_image);
                selected = v.findViewById(R.id.reg_thumb_selected);
                image.setClipToOutline(true);
            }
        }

        @NonNull @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_cafe_register_photo, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            Glide.with(h.image).load(draft.photos.get(position)).centerCrop().into(h.image);
            h.selected.setVisibility(position == 0 ? View.VISIBLE : View.GONE);
            h.itemView.setOnClickListener(v -> {
                int pos = h.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) showPhotoActions(pos);
            });
        }

        @Override
        public int getItemCount() { return draft.photos.size(); }
    }
}
