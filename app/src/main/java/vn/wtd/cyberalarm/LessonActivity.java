package vn.wtd.cyberalarm;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Đọc một bài học từ feed, cùng kiểu với lúc chuông reo nhưng không tính điểm và đóng được bất cứ lúc nào. */
public class LessonActivity extends Activity {
    static final String EXTRA_ID = "lesson_id";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Lesson l = new LessonBank(this).find(getIntent().getStringExtra(EXTRA_ID));
        if (l == null) {
            finish();
            return;
        }
        LinearLayout header = Ui.hbox(this);
        FrameLayout close = Ui.roundButton(this, R.drawable.ic_close, Ui.GLASS_LIGHT, Ui.TEXT, 44);
        close.setContentDescription("Đóng");
        close.setOnClickListener(v -> finish());
        header.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        header.addView(new View(this), Ui.weight(0));
        header.addView(Ui.text(this, l.items.length + " câu hỏi", 14, 0xB3FFFFFF, 600));

        String kicker = "Bài học, " + AlarmActivity.topicName(l.topic);
        LessonReader[] holder = new LessonReader[1];
        holder[0] = new LessonReader(this, l, kicker, header, new LessonReader.Host() {
            @Override public void onActive() { }
            @Override public void onAnswered(int k, boolean firstTry) { }
            @Override public void onWrong(int k, int count) { }
            @Override public void onAllAnswered(boolean clean) {
                TextView done = Ui.primary(LessonActivity.this, clean ? "Đúng hết, quay lại feed" : "Xong bài, quay lại feed");
                done.setOnClickListener(v -> finish());
                holder[0].footer().addView(done, Ui.lp(-1, -2, Ui.dp(LessonActivity.this, 8)));
                holder[0].scrollToEnd();
            }
        });
        setContentView(holder[0].view());
    }
}
