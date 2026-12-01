package com.example.dessertrip.ui.notification;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dessertrip.R;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 알림 목록: "오늘" 구역(아이콘 카드) + "이전 알림" 구역(간단 카드) + 아래 안내 문구
 */
class NotificationAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    interface Listener {
        void onClick(NotificationItem item);
        void onAnswer(NotificationItem item, boolean accept);
        void onReadAll();
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_CARD = 1;
    private static final int TYPE_SIMPLE = 2;
    private static final int TYPE_FOOTER = 3;

    /** 한 줄: 구역 제목 / 오늘 카드 / 이전 카드 / 안내 문구 */
    private static final class Row {
        final int type;
        final String text;
        final NotificationItem item;
        final boolean showReadAll;

        Row(int type, String text, NotificationItem item, boolean showReadAll) {
            this.type = type;
            this.text = text;
            this.item = item;
            this.showReadAll = showReadAll;
        }
    }

    private final Listener listener;
    private final List<Row> rows = new ArrayList<>();
    private LocalDateTime now = LocalDateTime.now();

    NotificationAdapter(Listener listener) {
        this.listener = listener;
    }

    /** items: 최신순. 비어 있으면 빈 안내만 보여준다. */
    void submit(List<NotificationItem> items, boolean hasUnread) {
        rows.clear();
        now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        List<NotificationItem> todays = new ArrayList<>();
        List<NotificationItem> earlier = new ArrayList<>();
        for (NotificationItem item : items) {
            if (NotificationTime.isToday(item.createdTime(), today)) todays.add(item);
            else earlier.add(item);
        }
        boolean readAllShown = false;
        if (!todays.isEmpty()) {
            rows.add(new Row(TYPE_HEADER, "오늘", null, hasUnread));
            readAllShown = true;
            for (NotificationItem item : todays) rows.add(new Row(TYPE_CARD, null, item, false));
        }
        if (!earlier.isEmpty()) {
            rows.add(new Row(TYPE_HEADER, "이전 알림", null, hasUnread && !readAllShown));
            for (NotificationItem item : earlier) rows.add(new Row(TYPE_SIMPLE, null, item, false));
        }
        rows.add(new Row(TYPE_FOOTER, items.isEmpty()
                ? "아직 도착한 알림이 없어요.\n최근 30일간의 알림을 확인할 수 있어요."
                : "최근 30일간의 알림을 확인할 수 있어요.", null, false));
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        int layout;
        switch (viewType) {
            case TYPE_HEADER: layout = R.layout.item_notification_header; break;
            case TYPE_CARD: layout = R.layout.item_notification_card; break;
            case TYPE_SIMPLE: layout = R.layout.item_notification_simple; break;
            default: layout = R.layout.item_notification_footer; break;
        }
        return new RecyclerView.ViewHolder(inflater.inflate(layout, parent, false)) { };
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        View v = holder.itemView;
        switch (row.type) {
            case TYPE_HEADER: {
                ((TextView) v.findViewById(R.id.tv_noti_section)).setText(row.text);
                View readAll = v.findViewById(R.id.btn_noti_read_all);
                readAll.setVisibility(row.showReadAll ? View.VISIBLE : View.GONE);
                readAll.setOnClickListener(x -> listener.onReadAll());
                // 첫 구역이 아니면 위 간격을 넓혀 구역을 나눈다 (Figma: 카드 끝 → "이전 알림" 29dp)
                v.setPadding(v.getPaddingLeft(), dp(v, position == 0 ? 18 : 17),
                        v.getPaddingRight(), v.getPaddingBottom());
                break;
            }
            case TYPE_CARD:
                bindCard(v, row.item);
                break;
            case TYPE_SIMPLE:
                bindSimple(v, row.item);
                break;
            default:
                ((TextView) v.findViewById(R.id.tv_noti_footer)).setText(row.text);
                break;
        }
    }

    private void bindCard(View v, NotificationItem item) {
        v.setBackgroundResource(item.read ? R.drawable.bg_noti_card : R.drawable.bg_noti_card_unread);
        ((ImageView) v.findViewById(R.id.iv_noti_icon)).setImageResource(iconFor(item));
        ((TextView) v.findViewById(R.id.tv_noti_meta))
                .setText(item.categoryLabel() + " · " + NotificationTime.relative(item.createdTime(), now));
        ((TextView) v.findViewById(R.id.tv_noti_title)).setText(item.title);
        TextView body = v.findViewById(R.id.tv_noti_body);
        body.setText(item.body);
        body.setVisibility(item.body == null || item.body.isEmpty() ? View.GONE : View.VISIBLE);

        View actions = v.findViewById(R.id.noti_actions);
        actions.setVisibility(item.actionable ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.btn_noti_accept).setOnClickListener(x -> listener.onAnswer(item, true));
        v.findViewById(R.id.btn_noti_reject).setOnClickListener(x -> listener.onAnswer(item, false));
        v.setOnClickListener(x -> listener.onClick(item));
    }

    private void bindSimple(View v, NotificationItem item) {
        ((TextView) v.findViewById(R.id.tv_noti_simple_title)).setText(item.title);
        String time = NotificationTime.relative(item.createdTime(), now);
        String body = item.body == null || item.body.isEmpty() ? time : item.body + " · " + time;
        ((TextView) v.findViewById(R.id.tv_noti_simple_body)).setText(body);
        v.findViewById(R.id.view_noti_simple_dot).setVisibility(item.read ? View.GONE : View.VISIBLE);
        v.setOnClickListener(x -> listener.onClick(item));
    }

    private static int iconFor(NotificationItem item) {
        switch (item.type) {
            case NotificationItem.FRIEND_REQUEST:
            case NotificationItem.FRIEND_ACCEPT:
                return R.drawable.ic_users;
            case NotificationItem.LIKE:
            case NotificationItem.COMMENT:
                return R.drawable.ic_heart_line;
            case NotificationItem.STICKER_REQUEST:
            case NotificationItem.STICKER_SHARE:
                return R.drawable.ic_book_open;
            default:
                return R.drawable.ic_bell;
        }
    }

    private static int dp(View v, int value) {
        return Math.round(value * v.getResources().getDisplayMetrics().density);
    }
}
