package dev.pages.grassic.grassickeyboard;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.InputConnection;
import android.widget.TextView;

public class GrassicInputMethodService extends InputMethodService {
    private boolean isShifted = false;
    private boolean isCapsLock = false;
    private long lastShiftClickTime = 0;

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
            R.id.k_z, R.id.k_x, R.id.k_c, R.id.k_v, R.id.k_b, R.id.k_n, R.id.k_m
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

        TextView delBtn = view.findViewById(R.id.k_del);
        if (delBtn != null) {
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    InputConnection ic = getCurrentInputConnection();
                    if (ic != null) ic.deleteSurroundingText(1, 0);
                }
            });
        }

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
