package dev.pages.grassic.grassickeyboard;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.InputConnection;
import android.widget.TextView;
import android.os.Handler;
import android.os.Looper;

public class GrassicInputMethodService extends InputMethodService {
    private boolean isShifted = false;
    private boolean isCapsLock = false;
    private long lastShiftClickTime = 0;

    // 用于处理长按连删的 Handler 和 Runnable
    private Handler mHandler = new Handler(Looper.getMainLooper());
    private Runnable mDeleteRunnable;

    @Override
    public boolean onEvaluateFullscreenMode() { return false; }
    @Override
    public boolean onEvaluateInputViewShown() { return true; }

    @Override
    public View onCreateInputView() {
        View view = getLayoutInflater().inflate(R.layout.keyboard, null);

        int[] letterIds = {
            R.id.k_q, R.id.k_w, R.id.k_e, R.id.k_r, R.id.k_t, R.id.k_y, R.id.k_u, R.id.k_i, R.id.k_o, R.id.k_p,
            R.id.k_a, R.id.k_s, R.id.k_d, R.id.k_f, R.id.k_g, R.id.k_h, R.id.k_j, R.id.k_k, R.id.k_l,
            R.id.k_z, R.id.k_x, R.id.k_c, R.id.k_v, R.id.k_b, R.id.k_n, R.id.k_m,
            R.id.k_1, R.id.k_2, R.id.k_3, R.id.k_4, R.id.k_5, R.id.k_6, R.id.k_7, R.id.k_8, R.id.k_9, R.id.k_0
        };
        
        for (int id : letterIds) {
            TextView btn = view.findViewById(id);
            if (btn != null) {
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String text = ((TextView) v).getText().toString();
                        if (isShifted || isCapsLock) text = text.toUpperCase();
                        commitText(text);
                        if (!isCapsLock) {
                            isShifted = false;
                            updateShiftState(view);
                        }
                    }
                });
            }
        }

        TextView shiftBtn = view.findViewById(R.id.k_shift);
        if (shiftBtn != null) {
            shiftBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    long currentTime = System.currentTimeMillis();
                    if (currentTime - lastShiftClickTime < 300) {
                        isCapsLock = !isCapsLock;
                        isShifted = isCapsLock;
                    } else {
                        if (!isCapsLock) isShifted = !isShifted;
                    }
                    lastShiftClickTime = currentTime;
                    updateShiftState(view);
                }
            });
        }

        // ---------------- 核心修改：DEL 键的长按连删逻辑 ----------------
        TextView delBtn = view.findViewById(R.id.k_del);
        if (delBtn != null) {
            // 单击直接删一个
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    deleteOneChar();
                }
            });

            // 长按连删逻辑
            delBtn.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    mDeleteRunnable = new Runnable() {
                        @Override
                        public void run() {
                            deleteOneChar();
                            // 每 50 毫秒删一个（速度极快）
                            mHandler.postDelayed(this, 50);
                        }
                    };
                    // 长按触发后，立刻开始连删
                    mHandler.post(mDeleteRunnable);
                    return true; // 返回 true 代表消费了长按事件
                }
            });

            // 当手指抬起或者移开时，停止连删
            delBtn.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, android.view.MotionEvent event) {
                    if (event.getAction() == android.view.MotionEvent.ACTION_UP || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                        if (mDeleteRunnable != null) {
                            mHandler.removeCallbacks(mDeleteRunnable);
                        }
                    }
                    return false;
                }
            });
        }
        // -------------------------------------------------------------

        TextView spaceBtn = view.findViewById(R.id.k_space);
        if (spaceBtn != null) {
            spaceBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { commitText(" "); }
            });
        }

        TextView enterBtn = view.findViewById(R.id.k_enter);
        if (enterBtn != null) {
            enterBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { sendDefaultEditorAction(true); }
            });
        }

        return view;
    }

    // 提取出单次删除的方法
    private void deleteOneChar() {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.deleteSurroundingText(1, 0);
        }
    }

    private void updateShiftState(View view) {
        int[] letterIds = {
            R.id.k_q, R.id.k_w, R.id.k_e, R.id.k_r, R.id.k_t, R.id.k_y, R.id.k_u, R.id.k_i, R.id.k_o, R.id.k_p,
            R.id.k_a, R.id.k_s, R.id.k_d, R.id.k_f, R.id.k_g, R.id.k_h, R.id.k_j, R.id.k_k, R.id.k_l,
            R.id.k_z, R.id.k_x, R.id.k_c, R.id.k_v, R.id.k_b, R.id.k_n, R.id.k_m
        };
        for (int id : letterIds) {
            TextView btn = view.findViewById(id);
            if (btn != null) {
                String base = btn.getText().toString();
                btn.setText((isShifted || isCapsLock) ? base.toUpperCase() : base.toLowerCase());
            }
        }
    }

    private void commitText(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(text, 1);
    }
}
