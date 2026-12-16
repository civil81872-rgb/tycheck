package com.tycheck.app;

import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** 최초 1회 개인정보 입력 화면 */
public class ProfileActivity extends AppCompatActivity {

    private final EditText[] edits = new EditText[Store.KEYS.length];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("내 정보 등록");
        Store store = new Store(this);

        int pad = dp(20);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        TextView info = new TextView(this);
        info.setText("처음 한 번만 입력하면 됩니다.\n입력한 정보는 이 휴대폰 안에만 저장됩니다.");
        info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        info.setPadding(0, 0, 0, dp(16));
        box.addView(info);

        for (int i = 0; i < Store.KEYS.length; i++) {
            TextView label = new TextView(this);
            label.setText(Store.LABELS[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            label.setPadding(0, dp(10), 0, dp(4));
            box.addView(label);

            EditText e = new EditText(this);
            e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            e.setSingleLine(true);
            String k = Store.KEYS[i];
            if (k.equals("birth") || k.equals("phone")) e.setInputType(InputType.TYPE_CLASS_NUMBER);
            e.setText(store.get(k));
            edits[i] = e;
            box.addView(e);
        }

        Button save = new Button(this);
        save.setText("저장");
        save.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        lp.topMargin = dp(24);
        box.addView(save, lp);

        save.setOnClickListener(v -> {
            if (edits[0].getText().toString().trim().isEmpty()) {
                Toast.makeText(this, "이름은 꼭 입력해 주세요", Toast.LENGTH_SHORT).show();
                return;
            }
            for (int i = 0; i < Store.KEYS.length; i++) {
                store.put(Store.KEYS[i], edits[i].getText().toString());
            }
            Toast.makeText(this, "저장했습니다", Toast.LENGTH_SHORT).show();
            finish();
        });

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        setContentView(sv);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
