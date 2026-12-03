package com.example.dessertrip.ui.archive.collect;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.example.dessertrip.data.GoogleCafeLinkRepository;
import com.example.dessertrip.data.GoogleCafeSearch;
import com.example.dessertrip.ui.collect.data.PlaceDto;
import com.example.dessertrip.databinding.ItemPlaceBinding;
import com.example.dessertrip.databinding.SheetPlaceSearchBinding;
import com.example.dessertrip.ui.collect.common.ViewModels;
import com.example.dessertrip.ui.archive.sticker.RegisterFlowViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * "장소 선택" 바텀시트 — 검색(서버 /places) → 지도 미리보기 → 결과 선택 → 적용
 * + 구글 카페 검색 결과도 아래에 붙인다. 구글 카페를 골라 적용하면 서버에 연결해(POST /cafes/google)
 *   우리 cafe_id 로 바꿔서 넣는다. 그래야 지도 핀(구글 카페) 위에 이 스티커가 뜬다. (구글 연동 부분 담당: 배시온)
 */
public class PlaceSearchSheet extends BottomSheetDialogFragment {
    private SheetPlaceSearchBinding b;
    private RegisterFlowViewModel vm;
    private PlaceAdapter adapter;
    private PlaceDto pending;

    // 구글 카페 검색 결과 (서버 결과와 합쳐서 보여준다)
    private static final String GOOGLE_PREFIX = "google:";
    private static final long GOOGLE_DEBOUNCE_MS = 450;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<PlaceDto> googlePlaces = new ArrayList<>();
    private Runnable googleTask;
    private int googleRequest;
    private boolean linking;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = SheetPlaceSearchBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = ViewModels.register(requireParentFragment());
        if (vm.form.getValue() != null) pending = vm.form.getValue().place;

        adapter = new PlaceAdapter();
        b.placeList.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.placeList.setAdapter(adapter);
        renderMap();

        b.queryInput.setText(vm.getPlaceQuery());
        b.queryInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable e) {
                vm.setPlaceQuery(e.toString());
                searchGoogle(e.toString());
                updateEmpty();
            }
        });
        b.cancelButton.setOnClickListener(v -> dismiss());
        b.applyButton.setOnClickListener(v -> apply());

        vm.places.observe(getViewLifecycleOwner(), list -> { showResults(); updateEmpty(); });
        searchGoogle(vm.getPlaceQuery());
        vm.placesLoading.observe(getViewLifecycleOwner(), l -> {
            b.placeProgress.setVisibility(Boolean.TRUE.equals(l) ? View.VISIBLE : View.GONE);
            updateEmpty();
        });
    }

    private void updateEmpty() {
        if (b == null) return;
        boolean loading = Boolean.TRUE.equals(vm.placesLoading.getValue());
        boolean empty = (vm.places.getValue() == null || vm.places.getValue().isEmpty()) && googlePlaces.isEmpty();
        b.placeEmpty.setVisibility(empty && !loading ? View.VISIBLE : View.GONE);
        b.placeEmpty.setText(vm.getPlaceQuery().isEmpty() ? "검색어를 입력해 주세요." : "검색 결과가 없어요.");
    }

    /** 지도 SDK 도입 전 자리표시자: 선택한 장소 이름만 표시 (sheet_place_search.xml 의 TODO 참고) */
    private void renderMap() {
        b.mapLabel.setVisibility(pending == null ? View.GONE : View.VISIBLE);
        b.mapHint.setVisibility(pending == null ? View.VISIBLE : View.GONE);
        if (pending != null) b.mapLabel.setText(pending.name);
    }

    /** 서버 결과 + (서버에 아직 없는) 구글 결과 */
    private void showResults() {
        List<PlaceDto> merged = new ArrayList<>();
        java.util.Set<String> linked = new java.util.HashSet<>();
        List<PlaceDto> server = vm.places.getValue();
        if (server != null) {
            for (PlaceDto p : server) {
                merged.add(p);
                if (p.googlePlaceId != null) linked.add(p.googlePlaceId);
            }
        }
        for (PlaceDto g : googlePlaces) {
            if (!linked.contains(g.googlePlaceId)) merged.add(g);
        }
        adapter.submit(merged);
    }

    private void searchGoogle(String raw) {
        final String query = raw == null ? "" : raw.trim();
        final int request = ++googleRequest;
        if (googleTask != null) handler.removeCallbacks(googleTask);
        if (query.isEmpty()) {
            googlePlaces.clear();
            showResults();
            return;
        }
        googleTask = () -> GoogleCafeSearch.searchText(requireContext(), query, null, list -> {
            if (b == null || request != googleRequest) return;   // 그사이 검색어가 바뀜
            googlePlaces.clear();
            for (GoogleCafeSearch.TextCafe c : list) {
                PlaceDto p = new PlaceDto(GOOGLE_PREFIX + c.placeId, c.name);
                p.address = c.address == null ? "" : c.address;
                p.latitude = c.position.latitude;
                p.longitude = c.position.longitude;
                p.googlePlaceId = c.placeId;
                googlePlaces.add(p);
            }
            showResults();
            updateEmpty();
        });
        handler.postDelayed(googleTask, GOOGLE_DEBOUNCE_MS);
    }

    /** 적용: 구글 카페면 서버에 연결해 우리 cafe_id 로 바꾼 뒤 넣는다 */
    private void apply() {
        if (linking) return;
        if (pending == null || !pending.id.startsWith(GOOGLE_PREFIX)) {
            vm.setPlace(pending);
            dismiss();
            return;
        }
        final PlaceDto picked = pending;
        linking = true;
        b.applyButton.setEnabled(false);
        new GoogleCafeLinkRepository(requireContext()).ensure(picked.googlePlaceId, picked.name, picked.address,
                picked.latitude == null ? 0 : picked.latitude, picked.longitude == null ? 0 : picked.longitude,
                new GoogleCafeLinkRepository.Result<GoogleCafeLinkRepository.LinkedCafe>() {
                    @Override public void onSuccess(@NonNull GoogleCafeLinkRepository.LinkedCafe data) {
                        linking = false;
                        if (b == null) return;
                        PlaceDto place = new PlaceDto(String.valueOf(data.cafeId), picked.name);
                        place.address = picked.address;
                        place.latitude = picked.latitude;
                        place.longitude = picked.longitude;
                        place.googlePlaceId = picked.googlePlaceId;
                        vm.setPlace(place);
                        dismiss();
                    }

                    @Override public void onFailed(@NonNull String message) {
                        linking = false;
                        if (b == null) return;
                        b.applyButton.setEnabled(true);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        if (googleTask != null) handler.removeCallbacks(googleTask);
        googleRequest++;
        b = null;
    }

    private class PlaceAdapter extends RecyclerView.Adapter<PlaceAdapter.VH> {
        private final List<PlaceDto> data = new ArrayList<>();

        void submit(List<PlaceDto> list) {
            data.clear();
            if (list != null) data.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemPlaceBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override public void onBindViewHolder(@NonNull VH h, int position) {
            final PlaceDto p = data.get(position);
            h.b.name.setText(p.name);
            h.b.address.setText(p.address);
            h.b.address.setVisibility(p.address == null || p.address.isEmpty() ? View.GONE : View.VISIBLE);
            h.b.check.setVisibility(pending != null && p.id.equals(pending.id) ? View.VISIBLE : View.INVISIBLE);
            h.b.getRoot().setOnClickListener(v -> {
                pending = p;
                notifyDataSetChanged();
                renderMap();
            });
        }

        @Override public int getItemCount() { return data.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemPlaceBinding b;
            VH(ItemPlaceBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
