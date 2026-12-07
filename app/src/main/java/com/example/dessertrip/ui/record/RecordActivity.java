package com.example.dessertrip.ui.record;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavGraph;
import androidx.navigation.fragment.NavHostFragment;

import com.example.dessertrip.R;

/**
 * 기록하기 플로우(촬영/갤러리 → 스티커 → 노트 → 저장 완료)를 담는 화면.
 * 내부 이동은 res/navigation/register_graph.xml 로 처리한다.
 *
 * 시작 방법
 *  - 하단 '기록하기' 탭: 그냥 startActivity (진입 화면부터 시작)
 *  - 도감에서 기존 항목의 노트 작성/수정: EXTRA_STICKER_ID 를 넣어 startActivity (노트 화면부터 시작)
 *  - 카페 상세의 '이 카페 기록하기': forCafe(...) 로 만든 Intent (진입 화면부터, 노트의 장소가 그 카페로 미리 채워짐)
 */
public class RecordActivity extends AppCompatActivity {

    public static final String EXTRA_STICKER_ID = "stickerId";
    public static final String EXTRA_CAFE_ID = "cafeId";
    public static final String EXTRA_CAFE_NAME = "cafeName";
    public static final String EXTRA_CAFE_ADDRESS = "cafeAddress";
    public static final String EXTRA_GOOGLE_PLACE_ID = "googlePlaceId";

    /** 카페 상세의 '이 카페 기록하기'용 Intent. cafeId 는 우리 DB 카페 번호(1 이상) */
    public static android.content.Intent forCafe(android.content.Context context, int cafeId, String name,
                                                 @androidx.annotation.Nullable String address,
                                                 @androidx.annotation.Nullable String googlePlaceId) {
        android.content.Intent intent = new android.content.Intent(context, RecordActivity.class);
        intent.putExtra(EXTRA_CAFE_ID, cafeId);
        intent.putExtra(EXTRA_CAFE_NAME, name);
        intent.putExtra(EXTRA_CAFE_ADDRESS, address);
        intent.putExtra(EXTRA_GOOGLE_PLACE_ID, googlePlaceId);
        return intent;
    }

    /**
     * 카페 상세에서 들어왔으면 그 카페를 장소로 돌려준다 (없으면 null).
     * 한 번 꺼내면 지워서, 사용자가 장소를 직접 지운 뒤 화면이 다시 그려져도 다시 채우지 않는다.
     */
    @androidx.annotation.Nullable
    public static com.example.dessertrip.ui.collect.data.PlaceDto takePresetPlace(android.app.Activity activity) {
        android.content.Intent intent = activity.getIntent();
        int cafeId = intent.getIntExtra(EXTRA_CAFE_ID, 0);
        String name = intent.getStringExtra(EXTRA_CAFE_NAME);
        if (cafeId <= 0 || name == null) return null;
        com.example.dessertrip.ui.collect.data.PlaceDto place =
                new com.example.dessertrip.ui.collect.data.PlaceDto(String.valueOf(cafeId), name);
        String address = intent.getStringExtra(EXTRA_CAFE_ADDRESS);
        if (address != null) place.address = address;
        place.googlePlaceId = intent.getStringExtra(EXTRA_GOOGLE_PLACE_ID);
        intent.removeExtra(EXTRA_CAFE_ID);
        return place;
    }

    /** 기록 플로우를 끝내고 도감 탭으로 돌아가게 한다 (MainActivity 가 RESULT_OK 를 받으면 도감을 보여 준다). */
    public static void finishToArchive(android.app.Activity activity) {
        activity.setResult(android.app.Activity.RESULT_OK);
        activity.finish();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_record);

        final View root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host);
        NavController nav = host.getNavController();

        // 그래프는 매번 설정해야 한다. 화면 회전 등으로 복원될 때는 NavController 가 저장된 백스택을 되살리고
        // 여기서 정한 시작 화면/인자는 무시한다.
        NavGraph graph = nav.getNavInflater().inflate(R.navigation.register_graph);
        Bundle args = null;
        long stickerId = getIntent().getLongExtra(EXTRA_STICKER_ID, -1L);
        if (stickerId != -1L) {
            graph.setStartDestination(R.id.noteFragment);
            args = new Bundle();
            args.putLong("stickerId", stickerId);
        }
        nav.setGraph(graph, args);

        // 카메라 화면만 검정 배경
        nav.addOnDestinationChangedListener((c, d, a) -> root.setBackgroundColor(
                d.getId() == R.id.cameraFragment ? Color.BLACK : ContextCompat.getColor(this, R.color.cream)));
    }
}
