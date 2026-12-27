package dev.pages.grassic.grassickeyboard;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
import android.widget.TextView;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

public class GrassicInputMethodService extends InputMethodService {
    private boolean isShifted = false;
    private boolean isCapsLock = false;
    private long lastShiftClickTime = 0;

    // 用于处理长按连删的 Handler 和 Runnable
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private Runnable mDeleteRunnable;

    // 两个输入层：字母层与符号层
    private View lettersView;
    private View symbolsView;

    // 符号层字符，按 keyboard_symbols.xml 中 tag="commit" 键的出现顺序填充
    private static final String[] SYMBOLS = {
        "!", "@", "#", "$", "%", "^", "&", "*", "(", ")",
        "-", "_", "=", "[", "]", "{", "}", "<", ">", "~",
        "/", "\\", ":", ";", ",", ".", "?", "\"", "'", "|"
    };

    @Override
    public boolean onEvaluateFullscreenMode() { return false; }
    @Override
    public boolean onEvaluateInputViewShown() { return true; }

    @Override
    public View onCreateInputView() {
        lettersView = buildLettersView();
        symbolsView = buildSymbolsView();
        return lettersView;
    }

    // ---------------- 字母层 ----------------
    private View buildLettersView() {
        final View view = getLayoutInflater().inflate(R.layout.keyboard, null);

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
                            updateShiftState();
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
                    updateShiftState();
                }
            });
        }

        bindDel((TextView) view.findViewById(R.id.k_del));
        bindSpace((TextView) view.findViewById(R.id.k_space));
        bindEnter((TextView) view.findViewById(R.id.k_enter));

        // 123 -> 切换到符号层
        TextView numBtn = view.findViewById(R.id.k_num);
        if (numBtn != null) {
            numBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { setInputView(symbolsView); }
            });
        }

        return view;
    }

    // ---------------- 符号层 ----------------
    private View buildSymbolsView() {
        final View view = getLayoutInflater().inflate(R.layout.keyboard_symbols, null);

        // 收集所有 tag="commit" 的符号键（深度优先，顺序与 SYMBOLS 数组一致），赋值并绑定上屏
        List<TextView> keys = new ArrayList<>();
        collectCommitKeys(view, keys);
        for (int i = 0; i < keys.size() && i < SYMBOLS.length; i++) {
            TextView key = keys.get(i);
            key.setText(SYMBOLS[i]);
            key.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    commitText(((TextView) v).getText().toString());
                }
            });
        }

        // ABC -> 切回字母层
        TextView abcBtn = view.findViewById(R.id.s_abc);
        if (abcBtn != null) {
            abcBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { setInputView(lettersView); }
            });
        }

        bindDel((TextView) view.findViewById(R.id.s_del));
        bindSpace((TextView) view.findViewById(R.id.s_space));
        bindEnter((TextView) view.findViewById(R.id.s_enter));

        return view;
    }

    private void collectCommitKeys(View root, List<TextView> out) {
        if (root instanceof TextView && "commit".equals(root.getTag())) {
            out.add((TextView) root);
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectCommitKeys(group.getChildAt(i), out);
            }
        }
    }

    // ---------------- 复用的功能键绑定 ----------------
    private void bindDel(final TextView delBtn) {
        if (delBtn == null) return;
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
                mHandler.post(mDeleteRunnable);
                return true; // 返回 true 代表消费了长按事件
            }
        });
        // 当手指抬起或者移开时，停止连删
        delBtn.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent event) {
                if (event.getAction() == android.view.MotionEvent.ACTION_UP
                        || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    if (mDeleteRunnable != null) {
                        mHandler.removeCallbacks(mDeleteRunnable);
                    }
                }
                return false;
            }
        });
    }

    private void bindSpace(TextView spaceBtn) {
        if (spaceBtn == null) return;
        spaceBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { commitText(" "); }
        });
    }

    private void bindEnter(TextView enterBtn) {
        if (enterBtn == null) return;
        enterBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { sendDefaultEditorAction(true); }
        });
    }

    // 提取出单次删除的方法
    private void deleteOneChar() {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.deleteSurroundingText(1, 0);
        }
    }

    private void updateShiftState() {
        if (lettersView == null) return;
        int[] letterIds = {
            R.id.k_q, R.id.k_w, R.id.k_e, R.id.k_r, R.id.k_t, R.id.k_y, R.id.k_u, R.id.k_i, R.id.k_o, R.id.k_p,
            R.id.k_a, R.id.k_s, R.id.k_d, R.id.k_f, R.id.k_g, R.id.k_h, R.id.k_j, R.id.k_k, R.id.k_l,
            R.id.k_z, R.id.k_x, R.id.k_c, R.id.k_v, R.id.k_b, R.id.k_n, R.id.k_m
        };
        for (int id : letterIds) {
            TextView btn = lettersView.findViewById(id);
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
