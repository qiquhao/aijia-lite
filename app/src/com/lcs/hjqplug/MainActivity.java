package com.lcs.hjqplug;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

public class MainActivity extends Activity {

    static final String BASE = "https://andlink.komect.com:443";
    static final String LOGIN = "https://base.hjq.komect.com";
    static final String UA = "UniApp;HjqAppCategory/Phone";
    static final String VER = "9.7.0";

    static final int C_BG = 0xFF2E7CF0;
    static final int C_BG_DARK = 0xFF2266D6;
    static final int C_CARD = 0xFFFFFFFF;
    static final int C_TEXT = 0xFF1B2430;
    static final int C_SUB = 0xFF7C828C;
    static final int C_LINE = 0xFFECEEF2;
    static final int C_PRIMARY = 0xFF2E7CF0;
    static final int C_GREEN = 0xFF2EAD6B;
    static final int C_RED = 0xFFE05555;
    static final int C_ORANGE = 0xFFF2784B;

    FrameLayout rootFrame, overlayHost;
    TextView toastView;
    LinearLayout rootBox, contentBox, loginCard, deviceBox, timerBox, listHeader;
    LinearLayout pwdBox, smsBox;
    TextView tvLogout, tabPwd, tabSms;
    View tabPwdLine, tabSmsLine;
    EditText etPhone, etPwd, etCode;
    SharedPreferences sp;
    ExecutorService ex = Executors.newSingleThreadExecutor();
    android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    Runnable toastHide;

    String jsessionid = "";
    String apiKey = "";
    String passId = "";
    String phone = "";
    int loginMode = 0;
    long lastClick = 0;

    JSONArray devices = new JSONArray();
    boolean inDevicePage = false;
    String curId = "";
    String curName = "";
    boolean curOnline = false;
    List<String[]> curInfos = new ArrayList<String[]>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            if (getActionBar() != null) getActionBar().hide();
            getWindow().setStatusBarColor(C_BG);
            getWindow().getDecorView().setSystemUiVisibility(0);
        } catch (Throwable ignored) {}
        sp = getSharedPreferences("hjq", 0);
        phone = sp.getString("phone", "");
        jsessionid = sp.getString("jsessionid", "");
        apiKey = sp.getString("apikey", "");
        passId = sp.getString("passid", "");

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(C_BG);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(C_BG);
        sv.setFillViewport(true);
        rootBox = new LinearLayout(this);
        rootBox.setOrientation(LinearLayout.VERTICAL);
        sv.addView(rootBox, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rootFrame.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlayHost = new FrameLayout(this);
        overlayHost.setVisibility(View.GONE);
        overlayHost.setClickable(true);
        rootFrame.addView(overlayHost, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        toastView = new TextView(this);
        toastView.setTextSize(13);
        toastView.setTextColor(Color.WHITE);
        toastView.setBackground(round(0xE6222427, 18));
        toastView.setPadding(dp(16), dp(9), dp(16), dp(9));
        toastView.setVisibility(View.GONE);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        tlp.bottomMargin = dp(48);
        rootFrame.addView(toastView, tlp);

        setContentView(rootFrame);

        buildTopBar();
        buildLoginCard();
        buildDeviceBox();
        buildFooter();
        refreshUiState();
        if (!apiKey.isEmpty()) {
            refreshDevices();
        }
    }

    int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp((int) radiusDp));
        return g;
    }

    GradientDrawable roundStroke(int color, float radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp((int) radiusDp));
        g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    void rippleBg(View v, int color, float radiusDp) {
        GradientDrawable g = round(color, radiusDp);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1F000000), g, null));
    }

    void rippleOutline(View v, int color, float radiusDp, int strokeColor) {
        GradientDrawable g = roundStroke(color, radiusDp, strokeColor, 1);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1F000000), g, null));
    }

    // ---------------- line icons (canvas drawn, no emoji) ----------------

    static class IconView extends View {
        int type;
        int color;
        Paint p;

        IconView(Context c, int type, int color) {
            super(c);
            this.type = type;
            this.color = color;
            p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h);
            float ox = (w - s) / 2f, oy = (h - s) / 2f;
            p.setStrokeWidth(s * 0.085f);
            float cx = ox + s / 2f, cy = oy + s / 2f;
            if (type == 0) { // power
                RectF r = new RectF(ox + s * 0.2f, oy + s * 0.22f, ox + s * 0.8f, oy + s * 0.82f);
                c.drawArc(r, -55, 290, false, p);
                c.drawLine(cx, oy + s * 0.14f, cx, oy + s * 0.48f, p);
            } else if (type == 1) { // lock
                RectF body = new RectF(ox + s * 0.24f, oy + s * 0.46f, ox + s * 0.76f, oy + s * 0.86f);
                c.drawRoundRect(body, s * 0.08f, s * 0.08f, p);
                RectF sh = new RectF(ox + s * 0.34f, oy + s * 0.16f, ox + s * 0.66f, oy + s * 0.56f);
                c.drawArc(sh, 180, 180, false, p);
                c.drawLine(ox + s * 0.34f, oy + s * 0.36f, ox + s * 0.34f, oy + s * 0.46f, p);
                c.drawLine(ox + s * 0.66f, oy + s * 0.36f, ox + s * 0.66f, oy + s * 0.46f, p);
            } else if (type == 2) { // plug
                RectF body = new RectF(ox + s * 0.26f, oy + s * 0.30f, ox + s * 0.74f, oy + s * 0.72f);
                c.drawRoundRect(body, s * 0.12f, s * 0.12f, p);
                c.drawLine(ox + s * 0.40f, oy + s * 0.30f, ox + s * 0.40f, oy + s * 0.12f, p);
                c.drawLine(ox + s * 0.60f, oy + s * 0.30f, ox + s * 0.60f, oy + s * 0.12f, p);
                c.drawLine(cx, oy + s * 0.72f, cx, oy + s * 0.90f, p);
            } else if (type == 3) { // back <
                c.drawLine(ox + s * 0.62f, oy + s * 0.24f, ox + s * 0.36f, oy + s * 0.5f, p);
                c.drawLine(ox + s * 0.36f, oy + s * 0.5f, ox + s * 0.62f, oy + s * 0.76f, p);
            } else if (type == 4) { // chevron >
                c.drawLine(ox + s * 0.38f, oy + s * 0.24f, ox + s * 0.64f, oy + s * 0.5f, p);
                c.drawLine(ox + s * 0.64f, oy + s * 0.5f, ox + s * 0.38f, oy + s * 0.76f, p);
            } else if (type == 5) { // refresh
                RectF r = new RectF(ox + s * 0.2f, oy + s * 0.2f, ox + s * 0.8f, oy + s * 0.8f);
                c.drawArc(r, -70, 300, false, p);
                c.drawLine(ox + s * 0.66f, oy + s * 0.16f, ox + s * 0.74f, oy + s * 0.32f, p);
                c.drawLine(ox + s * 0.74f, oy + s * 0.32f, ox + s * 0.57f, oy + s * 0.34f, p);
            } else if (type == 6) { // plus
                c.drawLine(ox + s * 0.2f, cy, ox + s * 0.8f, cy, p);
                c.drawLine(cx, oy + s * 0.2f, cx, oy + s * 0.8f, p);
            } else if (type == 7) { // clock
                RectF r = new RectF(ox + s * 0.18f, oy + s * 0.18f, ox + s * 0.82f, oy + s * 0.82f);
                c.drawOval(r, p);
                c.drawLine(cx, cy, cx, oy + s * 0.32f, p);
                c.drawLine(cx, cy, ox + s * 0.68f, cy + s * 0.1f, p);
            } else if (type == 8) { // delete x
                c.drawLine(ox + s * 0.28f, oy + s * 0.28f, ox + s * 0.72f, oy + s * 0.72f, p);
                c.drawLine(ox + s * 0.72f, oy + s * 0.28f, ox + s * 0.28f, oy + s * 0.72f, p);
            }
        }
    }

    View icon(int type, int color, int sizeDp) {
        IconView v = new IconView(this, type, color);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return v;
    }

    // ---------------- widgets ----------------

    View divider() {
        View v = new View(this);
        v.setBackgroundColor(C_LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    TextView textButton(String text, int color, int sizeSp) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        t.setClickable(true);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14000000), null, null));
        return t;
    }

    TextView solidButton(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(16), dp(11), dp(16), dp(11));
        rippleBg(t, C_PRIMARY, 8);
        t.setClickable(true);
        return t;
    }

    TextView outlineButton(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(C_PRIMARY);
        t.setPadding(dp(14), dp(9), dp(14), dp(9));
        rippleOutline(t, C_CARD, 8, C_LINE);
        t.setClickable(true);
        return t;
    }

    TextView segButton(String text, boolean active) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(9), dp(10), dp(9));
        t.setClickable(true);
        styleSeg(t, active);
        return t;
    }

    void styleSeg(TextView t, boolean active) {
        if (active) {
            rippleBg(t, C_PRIMARY, 8);
            t.setTextColor(Color.WHITE);
            t.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            rippleOutline(t, C_CARD, 8, C_LINE);
            t.setTextColor(C_TEXT);
            t.setTypeface(Typeface.DEFAULT);
        }
    }

    LinearLayout panel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackground(round(C_CARD, 14));
        return p;
    }

    EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setTextSize(15);
        e.setTextColor(C_TEXT);
        e.setHintTextColor(0xFFA9AFB8);
        e.setBackground(roundStroke(0xFFF5F7FB, 8, C_LINE, 1));
        e.setPadding(dp(12), dp(11), dp(12), dp(11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        e.setLayoutParams(lp);
        return e;
    }

    TextView smallLabel(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(C_SUB);
        t.setPadding(0, dp(12), 0, dp(6));
        return t;
    }

    // ---------------- toast / modal ----------------

    void toast(final String s) {
        runOnUiThread(new Runnable() {
            public void run() {
                toastView.setText(s);
                toastView.setVisibility(View.VISIBLE);
                toastView.setAlpha(1f);
                if (toastHide != null) handler.removeCallbacks(toastHide);
                toastHide = new Runnable() {
                    public void run() {
                        toastView.setVisibility(View.GONE);
                    }
                };
                handler.postDelayed(toastHide, 2200);
            }
        });
    }

    void status(final String s) { toast(s); }

    void showModal(String title, View content, String negText, String posText, final Runnable onPos) {
        overlayHost.removeAllViews();
        overlayHost.setVisibility(View.VISIBLE);
        overlayHost.setBackgroundColor(0x99000000);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(round(C_CARD, 12));
        panel.setClickable(true);
        panel.setPadding(dp(18), dp(16), dp(18), dp(10));

        if (title != null) {
            TextView t = new TextView(this);
            t.setText(title);
            t.setTextSize(16);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(C_TEXT);
            t.setPadding(0, 0, 0, dp(6));
            panel.addView(t);
        }
        panel.addView(content);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        btnRow.setPadding(0, dp(8), 0, 0);
        if (negText != null) {
            TextView neg = textButton(negText, C_SUB, 14);
            neg.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { dismissModal(); }
            });
            btnRow.addView(neg);
        }
        if (posText != null) {
            TextView pos = textButton(posText, C_PRIMARY, 14);
            pos.setTypeface(Typeface.DEFAULT_BOLD);
            pos.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    dismissModal();
                    if (onPos != null) onPos.run();
                }
            });
            btnRow.addView(pos);
        }
        panel.addView(btnRow);

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        plp.setMargins(dp(22), 0, dp(22), 0);
        overlayHost.addView(panel, plp);
    }

    void dismissModal() {
        overlayHost.removeAllViews();
        overlayHost.setVisibility(View.GONE);
    }

    boolean clickOk() {
        long now = System.currentTimeMillis();
        if (now - lastClick < 700) return false;
        lastClick = now;
        return true;
    }

    // ---------------- layout ----------------

    void buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(18), dp(14), dp(10), dp(6));
        TextView title = new TextView(this);
        title.setText("爱家");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.WHITE);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(title);
        tvLogout = textButton("退出", 0xCCFFFFFF, 14);
        tvLogout.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!clickOk()) return;
                logout();
            }
        });
        bar.addView(tvLogout);
        rootBox.addView(bar);
    }

    void buildLoginCard() {
        loginCard = new LinearLayout(this);
        loginCard.setOrientation(LinearLayout.VERTICAL);
        loginCard.setBackground(round(C_CARD, 14));
        loginCard.setPadding(dp(16), dp(4), dp(16), dp(18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(10), dp(16), 0);
        loginCard.setLayoutParams(lp);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout tab1 = new LinearLayout(this);
        tab1.setOrientation(LinearLayout.VERTICAL);
        tab1.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        tabPwd = new TextView(this);
        tabPwd.setText("密码登录");
        tabPwd.setTextSize(15);
        tabPwd.setGravity(Gravity.CENTER);
        tabPwd.setPadding(0, dp(14), 0, dp(10));
        tabPwd.setClickable(true);
        tab1.addView(tabPwd);
        tabPwdLine = new View(this);
        tabPwdLine.setBackgroundColor(C_PRIMARY);
        tabPwdLine.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));
        tab1.addView(tabPwdLine);
        tabs.addView(tab1);

        LinearLayout tab2 = new LinearLayout(this);
        tab2.setOrientation(LinearLayout.VERTICAL);
        tab2.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        tabSms = new TextView(this);
        tabSms.setText("验证码登录");
        tabSms.setTextSize(15);
        tabSms.setGravity(Gravity.CENTER);
        tabSms.setPadding(0, dp(14), 0, dp(10));
        tabSms.setClickable(true);
        tab2.addView(tabSms);
        tabSmsLine = new View(this);
        tabSmsLine.setBackgroundColor(C_PRIMARY);
        tabSmsLine.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));
        tab2.addView(tabSmsLine);
        tabs.addView(tab2);
        loginCard.addView(tabs);
        loginCard.addView(divider());

        tabPwd.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { setLoginMode(0); }
        });
        tabSms.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { setLoginMode(1); }
        });

        etPhone = field("手机号", InputType.TYPE_CLASS_PHONE);
        etPhone.setText(phone);
        loginCard.addView(etPhone);

        pwdBox = new LinearLayout(this);
        pwdBox.setOrientation(LinearLayout.VERTICAL);
        etPwd = field("登录密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pwdBox.addView(etPwd);
        TextView btnLogin = solidButton("登录");
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(16);
        btnLogin.setLayoutParams(blp);
        btnLogin.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doPasswdLogin(); }
        });
        pwdBox.addView(btnLogin);
        loginCard.addView(pwdBox);

        smsBox = new LinearLayout(this);
        smsBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout smsRow = new LinearLayout(this);
        smsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(10);
        smsRow.setLayoutParams(slp);
        etCode = field("短信验证码", InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        clp.topMargin = 0;
        etCode.setLayoutParams(clp);
        smsRow.addView(etCode);
        TextView btnCode = outlineButton("获取验证码");
        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cblp.leftMargin = dp(8);
        btnCode.setLayoutParams(cblp);
        btnCode.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doSms(); }
        });
        smsRow.addView(btnCode);
        smsBox.addView(smsRow);
        TextView btnSmsLogin = solidButton("登录");
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sblp.topMargin = dp(16);
        btnSmsLogin.setLayoutParams(sblp);
        btnSmsLogin.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doSms(); }
        });
        smsBox.addView(btnSmsLogin);
        loginCard.addView(smsBox);

        setLoginMode(0);
        rootBox.addView(loginCard);
    }

    void setLoginMode(int m) {
        loginMode = m;
        tabPwd.setTextColor(m == 0 ? C_TEXT : C_SUB);
        tabPwd.setTypeface(m == 0 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tabSms.setTextColor(m == 1 ? C_TEXT : C_SUB);
        tabSms.setTypeface(m == 1 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tabPwdLine.setVisibility(m == 0 ? View.VISIBLE : View.INVISIBLE);
        tabSmsLine.setVisibility(m == 1 ? View.VISIBLE : View.INVISIBLE);
        pwdBox.setVisibility(m == 0 ? View.VISIBLE : View.GONE);
        smsBox.setVisibility(m == 1 ? View.VISIBLE : View.GONE);
    }

    void buildFooter() {
        TextView footer = new TextView(this);
        footer.setText("免责声明：本软件为个人学习交流项目，与移动爱家官方无关；使用本软件产生的任何后果由使用者自行承担。\n作者微信：duiin66");
        footer.setTextSize(11);
        footer.setTextColor(0xB3FFFFFF);
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(dp(3), 1f);
        footer.setPadding(dp(24), dp(18), dp(24), dp(24));
        rootBox.addView(footer);
    }

    void buildDeviceBox() {
        contentBox = new LinearLayout(this);
        contentBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(8), dp(16), dp(24));
        contentBox.setLayoutParams(lp);
        rootBox.addView(contentBox);

        listHeader = new LinearLayout(this);
        listHeader.setOrientation(LinearLayout.HORIZONTAL);
        listHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this);
        t.setText("我的设备");
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.WHITE);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        listHeader.addView(t);
        TextView refresh = textButton("刷新", 0xE6FFFFFF, 13);
        refresh.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!clickOk()) return;
                refreshDevices();
            }
        });
        listHeader.addView(refresh);
        contentBox.addView(listHeader);

        deviceBox = new LinearLayout(this);
        deviceBox.setOrientation(LinearLayout.VERTICAL);
        contentBox.addView(deviceBox);
    }

    void refreshUiState() {
        runOnUiThread(new Runnable() {
            public void run() {
                boolean logged = !apiKey.isEmpty();
                loginCard.setVisibility(logged ? View.GONE : View.VISIBLE);
                contentBox.setVisibility(logged ? View.VISIBLE : View.GONE);
                tvLogout.setVisibility(logged ? View.VISIBLE : View.GONE);
            }
        });
    }

    void logout() {
        apiKey = "";
        jsessionid = "";
        passId = "";
        sp.edit().remove("apikey").remove("jsessionid").remove("passid").apply();
        devices = new JSONArray();
        deviceBox.removeAllViews();
        inDevicePage = false;
        listHeader.setVisibility(View.VISIBLE);
        refreshUiState();
        toast("已退出登录");
    }

    @Override
    public void onBackPressed() {
        if (overlayHost.getVisibility() == View.VISIBLE) {
            dismissModal();
            return;
        }
        if (inDevicePage) {
            inDevicePage = false;
            renderDevices();
        } else {
            super.onBackPressed();
        }
    }

    // ---------------- login ----------------

    void doPasswdLogin() {
        if (!clickOk()) return;
        phone = etPhone.getText().toString().trim();
        final String pwd = etPwd.getText().toString().trim();
        if (phone.length() < 5 || pwd.isEmpty()) { toast("请输入手机号和密码"); return; }
        toast("登录中...");
        ex.execute(new Runnable() {
            public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("userAccount", phone);
                    body.put("authType", "10");
                    body.put("authdata", sha1("fetion.com.cn:" + pwd));
                    body.put("virtualAuthdata", md5(pwd));
                    Resp r = Http.postJson(LOGIN + "/base/user/passwdLogin", body.toString(), baseHeaders());
                    String cookie = findCookie(r, "JSESSIONID");
                    JSONObject j = new JSONObject(r.body);
                    if (!"1000000".equals(j.optString("code"))) {
                        toast("登录失败: " + j.optString("message") + " (" + j.optString("code") + ")");
                        return;
                    }
                    jsessionid = cookie;
                    JSONObject d = j.optJSONObject("data");
                    passId = d != null ? d.optString("passId") : "";
                    sp.edit().putString("phone", phone).putString("jsessionid", jsessionid).putString("passid", passId).apply();
                    toast("登录成功");
                    fetchApiKey();
                } catch (Exception e) {
                    toast("登录异常: " + e);
                }
            }
        });
    }

    void doSms() {
        if (!clickOk()) return;
        phone = etPhone.getText().toString().trim();
        if (phone.length() < 5) { toast("请输入手机号"); return; }
        final String code = etCode.getText().toString().trim();
        if (code.isEmpty()) {
            toast("发送验证码中...");
            ex.execute(new Runnable() {
                public void run() {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("phoneNumber", aesHex(phone));
                        Resp r = Http.postJson(LOGIN + "/login/user/uniAuth/sendSmsCode", body.toString(), baseHeaders());
                        JSONObject j = new JSONObject(r.body);
                        toast("验证码请求: " + j.optString("code") + " " + j.optString("message"));
                    } catch (Exception e) {
                        toast("验证码请求异常: " + e);
                    }
                }
            });
            return;
        }
        toast("验证码登录中...");
        ex.execute(new Runnable() {
            public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("phoneNumber", aesHex(phone));
                    body.put("smsCode", code);
                    Resp r = Http.postJson(LOGIN + "/login/user/uniAuth/smsCodeLogin", body.toString(), baseHeaders());
                    String cookie = findCookie(r, "JSESSIONID");
                    JSONObject j = new JSONObject(r.body);
                    if (!"1000000".equals(j.optString("code"))) {
                        toast("登录失败: " + j.optString("message") + " (" + j.optString("code") + ")");
                        return;
                    }
                    jsessionid = cookie;
                    JSONObject d = j.optJSONObject("data");
                    passId = d != null ? d.optString("passId") : "";
                    sp.edit().putString("phone", phone).putString("jsessionid", jsessionid).putString("passid", passId).apply();
                    toast("登录成功");
                    fetchApiKey();
                } catch (Exception e) {
                    toast("登录异常: " + e);
                }
            }
        });
    }

    void fetchApiKey() throws Exception {
        String[] envs = new String[]{"11", "20", "0", "1", "10", "2"};
        String last = "";
        for (String env : envs) {
            String hdr = jsessionid + ":010108:" + env;
            java.util.HashMap<String, String> h = baseHeaders();
            h.put("API_KEY", hdr);
            Resp r = Http.get(BASE + "/espapi/cloud/json/loginByApp?cloudName=CMCC&keyType=0", h);
            JSONObject j = new JSONObject(r.body);
            last = r.body;
            if (j.optInt("resultCode", -1) == 0 && !j.optString("key").isEmpty()) {
                apiKey = j.optString("key");
                sp.edit().putString("apikey", apiKey).apply();
                refreshUiState();
                loadDevicesSync();
                return;
            }
        }
        toast("获取平台凭证失败: " + last);
    }

    // ---------------- devices ----------------

    void refreshDevices() {
        if (apiKey.isEmpty()) { toast("请先登录"); return; }
        toast("加载设备中...");
        ex.execute(new Runnable() {
            public void run() {
                try { loadDevicesSync(); } catch (Exception e) { toast("加载设备异常: " + e); }
            }
        });
    }

    void loadDevicesSync() throws Exception {
        java.util.HashMap<String, String> h = baseHeaders();
        h.put("API_KEY", apiKey);
        String url = BASE + "/espapi/v3/cloud/json/family/devices/list?checkPersistent=true&getAndMuCamera=false&getHyRouter=false&getShared=true&isDescOrder=false&getSource=true&getSecurityDevice=false&getCategoryInfo=false&getSharedFamily=true";
        Resp r = Http.get(url, h);
        JSONObject j = new JSONObject(r.body);
        if (j.optInt("resultCode", -1) != 0) {
            if (j.optInt("resultCode", -1) == 2) { apiKey = ""; sp.edit().remove("apikey").apply(); refreshUiState(); }
            toast("设备列表失败: " + r.body);
            return;
        }
        devices = j.optJSONArray("devices");
        if (devices == null) devices = new JSONArray();
        renderDevices();
    }

    String devId(JSONObject d) {
        String id = d.optString("deviceId");
        if (id == null || id.isEmpty()) id = d.optString("id");
        return id;
    }

    String devName(JSONObject d) {
        JSONArray ps = d.optJSONArray("parameters");
        if (ps != null) {
            for (int i = 0; i < ps.length(); i++) {
                JSONObject p = ps.optJSONObject(i);
                if (p == null) continue;
                String n = p.optString("name");
                if ("deviceName".equalsIgnoreCase(n) || "name".equalsIgnoreCase(n)) {
                    String v = p.optString("value");
                    if (!v.isEmpty()) return v;
                }
            }
        }
        String[] keys = new String[]{"deviceName", "name", "desc", "typeName"};
        for (String k : keys) {
            String t = d.optString(k);
            if (t != null && !t.isEmpty()) return t;
        }
        return devId(d);
    }

    void renderDevices() {
        runOnUiThread(new Runnable() {
            public void run() {
                inDevicePage = false;
                listHeader.setVisibility(View.VISIBLE);
                deviceBox.removeAllViews();
                if (devices.length() == 0) {
                    TextView empty = new TextView(MainActivity.this);
                    empty.setText("暂无设备");
                    empty.setTextSize(14);
                    empty.setTextColor(0xCCFFFFFF);
                    empty.setPadding(dp(4), dp(18), 0, 0);
                    deviceBox.addView(empty);
                    return;
                }
                for (int i = 0; i < devices.length(); i++) {
                    final JSONObject d = devices.optJSONObject(i);
                    if (d == null) continue;
                    String name = devName(d);
                    boolean conn = d.optBoolean("connected", false);

                    LinearLayout card = panel();
                    LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    llp.topMargin = dp(10);
                    card.setLayoutParams(llp);
                    card.setClickable(true);
                    card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x14000000), round(C_CARD, 14), null));
                    card.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            if (!clickOk()) return;
                            openDevice(d);
                        }
                    });

                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(16), dp(16), dp(12), dp(16));

                    LinearLayout iconWrap = new LinearLayout(MainActivity.this);
                    iconWrap.setGravity(Gravity.CENTER);
                    iconWrap.setBackground(round(0xFFEAF2FF, 22));
                    iconWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
                    iconWrap.addView(icon(2, C_PRIMARY, 24));
                    row.addView(iconWrap);

                    LinearLayout col = new LinearLayout(MainActivity.this);
                    col.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                    clp.leftMargin = dp(12);
                    col.setLayoutParams(clp);
                    TextView tvName = new TextView(MainActivity.this);
                    tvName.setText(name);
                    tvName.setTextSize(17);
                    tvName.setTypeface(Typeface.DEFAULT_BOLD);
                    tvName.setTextColor(C_TEXT);
                    col.addView(tvName);
                    TextView tvState = new TextView(MainActivity.this);
                    tvState.setText(conn ? "设备在线" : "设备离线");
                    tvState.setTextSize(12);
                    tvState.setTextColor(conn ? C_GREEN : C_SUB);
                    tvState.setPadding(0, dp(2), 0, 0);
                    col.addView(tvState);
                    row.addView(col);

                    row.addView(icon(4, 0xFFB4BAC4, 16));
                    card.addView(row);
                    deviceBox.addView(card);
                }
            }
        });
    }

    static final String[] SWITCH_PREFIX = new String[]{"switch", "power", "outlet", "relay", "onoff", "plug"};

    boolean isControlParam(String n, String v) {
        String l = n.toLowerCase();
        if (l.equals("child_lock") || l.equals("childlock")) return true;
        for (String pre : SWITCH_PREFIX) {
            if (l.startsWith(pre)) return true;
        }
        return "0".equals(v) || "1".equals(v);
    }

    String labelFor(String n) {
        String l = n.toLowerCase();
        if (l.equals("child_lock") || l.equals("childlock")) return "童锁";
        if (l.equals("powerstatus") || l.equals("power")) return "电源";
        if (l.equals("outletstatus")) return "插座";
        if (l.equals("switchstatus")) return "开关";
        if (l.equals("switch_led")) return "灯光";
        if (l.startsWith("switch_")) return "开关 " + n.substring(7);
        if (l.equals("switch") || l.equals("onoff") || l.equals("switch1")) return "开关";
        return n;
    }

    int ctrlRank(String label) {
        if (label.equals("童锁")) return 90;
        if (label.equals("电源")) return 0;
        if (label.startsWith("开关")) return 10;
        if (label.equals("插座")) return 20;
        if (label.equals("灯光")) return 30;
        return 50;
    }

    void parseParamsAndShow(final String name, final String id, final JSONArray ps) {
        List<String[]> ctrls = new ArrayList<String[]>();
        List<String[]> infos = new ArrayList<String[]>();
        if (ps != null) {
            for (int i = 0; i < ps.length(); i++) {
                JSONObject p = ps.optJSONObject(i);
                if (p == null) continue;
                String n = p.optString("name");
                String v = p.optString("value");
                if (n == null || n.isEmpty()) continue;
                if (isControlParam(n, v)) ctrls.add(new String[]{n, v, labelFor(n)});
                else infos.add(new String[]{n, v});
            }
        }
        Collections.sort(ctrls, new Comparator<String[]>() {
            public int compare(String[] a, String[] b) {
                int ra = ctrlRank(a[2]);
                int rb = ctrlRank(b[2]);
                if (ra != rb) return ra - rb;
                return a[2].compareTo(b[2]);
            }
        });
        showDevicePanel(name, id, ctrls, infos);
    }

    void openDevice(final JSONObject d) {
        final String id = devId(d);
        final String name = devName(d);
        curOnline = d.optBoolean("connected", false);
        inDevicePage = true;
        ex.execute(new Runnable() {
            public void run() {
                try {
                    java.util.HashMap<String, String> h = baseHeaders();
                    h.put("API_KEY", apiKey);
                    Resp r = Http.get(BASE + "/espapi/v3/cloud/json/family/devices/parameters/get?deviceId=" + id, h);
                    JSONObject j = new JSONObject(r.body);
                    if (j.optInt("resultCode", -1) != 0) {
                        toast("参数读取失败: " + r.body);
                        return;
                    }
                    JSONArray ds = j.optJSONArray("devices");
                    JSONObject dev = (ds != null && ds.length() > 0) ? ds.optJSONObject(0) : null;
                    JSONArray ps = dev != null ? dev.optJSONArray("parameters") : null;
                    parseParamsAndShow(name, id, ps);
                } catch (Exception e) {
                    toast("参数读取异常: " + e);
                }
            }
        });
    }

    void showDevicePanel(final String name, final String id, final List<String[]> ctrls, final List<String[]> infos) {
        runOnUiThread(new Runnable() {
            public void run() {
                listHeader.setVisibility(View.GONE);
                deviceBox.removeAllViews();
                curId = id;
                curName = name;
                curInfos = infos;

                // top bar: back + centered name + info
                LinearLayout top = new LinearLayout(MainActivity.this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                top.setPadding(0, dp(4), 0, dp(4));
                LinearLayout backWrap = new LinearLayout(MainActivity.this);
                backWrap.setGravity(Gravity.CENTER);
                backWrap.setPadding(dp(4), dp(10), dp(16), dp(10));
                backWrap.setClickable(true);
                backWrap.addView(icon(3, Color.WHITE, 18));
                backWrap.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!clickOk()) return;
                        renderDevices();
                    }
                });
                top.addView(backWrap);
                TextView tvTitle = new TextView(MainActivity.this);
                tvTitle.setText(name);
                tvTitle.setTextSize(19);
                tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                tvTitle.setTextColor(Color.WHITE);
                tvTitle.setGravity(Gravity.CENTER);
                tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                tvTitle.setClickable(true);
                tvTitle.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!clickOk()) return;
                        showInfoDialog();
                    }
                });
                top.addView(tvTitle);
                TextView infoBtn = textButton("设备信息", 0xCCFFFFFF, 12);
                infoBtn.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!clickOk()) return;
                        showInfoDialog();
                    }
                });
                top.addView(infoBtn);
                deviceBox.addView(top);

                // hero: plug icon + status
                LinearLayout hero = new LinearLayout(MainActivity.this);
                hero.setOrientation(LinearLayout.VERTICAL);
                hero.setGravity(Gravity.CENTER_HORIZONTAL);
                hero.setPadding(0, dp(10), 0, dp(16));
                LinearLayout plugWrap = new LinearLayout(MainActivity.this);
                plugWrap.setGravity(Gravity.CENTER);
                plugWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
                plugWrap.addView(icon(2, Color.WHITE, 40));
                hero.addView(plugWrap);
                TextView onlineTv = new TextView(MainActivity.this);
                onlineTv.setText(curOnline ? "设备在线" : "设备离线");
                onlineTv.setTextSize(13);
                onlineTv.setTextColor(0xE6FFFFFF);
                onlineTv.setPadding(0, dp(6), 0, 0);
                hero.addView(onlineTv);
                deviceBox.addView(hero);

                // control cards
                if (ctrls.isEmpty()) {
                    TextView none = new TextView(MainActivity.this);
                    none.setText("暂无可控制的开关参数");
                    none.setTextSize(13);
                    none.setTextColor(0xCCFFFFFF);
                    none.setPadding(dp(2), dp(14), 0, 0);
                    deviceBox.addView(none);
                } else {
                    for (int ci = 0; ci < ctrls.size(); ci++) {
                        final String pname = ctrls.get(ci)[0];
                        final String pval = ctrls.get(ci)[1];
                        final String plabel = ctrls.get(ci)[2];
                        final boolean on = "1".equals(pval);
                        final boolean isLock = plabel.equals("童锁");

                        LinearLayout card = panel();
                        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        clp.topMargin = dp(10);
                        card.setLayoutParams(clp);

                        LinearLayout row = new LinearLayout(MainActivity.this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(dp(16), dp(16), dp(14), dp(16));

                        LinearLayout iconWrap = new LinearLayout(MainActivity.this);
                        iconWrap.setGravity(Gravity.CENTER);
                        iconWrap.setBackground(round(isLock ? 0xFFFFF0E6 : 0xFFEAF2FF, 22));
                        iconWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
                        iconWrap.addView(icon(isLock ? 1 : 0, isLock ? C_ORANGE : C_PRIMARY, 24));
                        row.addView(iconWrap);

                        LinearLayout col = new LinearLayout(MainActivity.this);
                        col.setOrientation(LinearLayout.VERTICAL);
                        LinearLayout.LayoutParams colp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                        colp.leftMargin = dp(12);
                        col.setLayoutParams(colp);
                        TextView t = new TextView(MainActivity.this);
                        t.setText(plabel);
                        t.setTextSize(17);
                        t.setTextColor(C_TEXT);
                        col.addView(t);
                        final TextView st = new TextView(MainActivity.this);
                        st.setTextSize(12);
                        st.setPadding(0, dp(2), 0, 0);
                        col.addView(st);
                        row.addView(col);

                        final TextView btn = outlineButton("");
                        btn.setPadding(dp(14), dp(9), dp(14), dp(9));
                        applyCtrlUi(st, btn, isLock, on);
                        btn.setOnClickListener(new View.OnClickListener() {
                            public void onClick(View v) {
                                if (!clickOk()) return;
                                boolean newOn = !on;
                                applyCtrlUi(st, btn, isLock, newOn);
                                sendControl(id, pname, newOn ? "1" : "0", name, st, btn, isLock, on);
                            }
                        });
                        row.addView(btn);
                        card.addView(row);
                        deviceBox.addView(card);
                    }
                }

                // timer section
                TextView section = new TextView(MainActivity.this);
                section.setText("定时与倒计时");
                section.setTextSize(15);
                section.setTypeface(Typeface.DEFAULT_BOLD);
                section.setTextColor(Color.WHITE);
                section.setPadding(dp(2), dp(20), 0, dp(8));
                deviceBox.addView(section);

                LinearLayout timerBtns = new LinearLayout(MainActivity.this);
                timerBtns.setOrientation(LinearLayout.HORIZONTAL);
                final String swName = ctrls.isEmpty() ? "switch_1" : ctrls.get(0)[0];
                TextView bAdd = outlineButton("添加定时");
                bAdd.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                bAdd.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!clickOk()) return;
                        showAddTimerDialog(id, swName);
                    }
                });
                timerBtns.addView(bAdd);
                TextView bCd = outlineButton("倒计时");
                LinearLayout.LayoutParams cdlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                cdlp.leftMargin = dp(10);
                bCd.setLayoutParams(cdlp);
                bCd.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!clickOk()) return;
                        showCountdownDialog(id, swName);
                    }
                });
                timerBtns.addView(bCd);
                deviceBox.addView(timerBtns);

                timerBox = new LinearLayout(MainActivity.this);
                timerBox.setOrientation(LinearLayout.VERTICAL);
                deviceBox.addView(timerBox);

                fetchTimeTasks(id, swName);
            }
        });
    }

    void applyCtrlUi(TextView st, TextView btn, boolean isLock, boolean on) {
        if (isLock) {
            st.setText(on ? "已锁定，插座按键失效" : "未锁定");
        } else {
            st.setText(on ? "已开启" : "已关闭");
        }
        st.setTextColor(on ? (isLock ? C_ORANGE : C_GREEN) : C_SUB);
        String btnText = isLock ? (on ? "解锁" : "锁定") : (on ? "关闭" : "打开");
        btn.setText(btnText);
        if (on) {
            rippleOutline(btn, C_CARD, 8, C_LINE);
            btn.setTextColor(C_TEXT);
            btn.setTypeface(Typeface.DEFAULT);
        } else {
            rippleBg(btn, C_PRIMARY, 8);
            btn.setTextColor(Color.WHITE);
            btn.setTypeface(Typeface.DEFAULT_BOLD);
        }
    }

    // ---------------- info / rename ----------------

    void showInfoDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < curInfos.size(); i++) {
            String k = curInfos.get(i)[0];
            String v = curInfos.get(i)[1];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(6), 0, dp(6));
            TextView tk = new TextView(this);
            tk.setText(k);
            tk.setTextSize(14);
            tk.setTextColor(C_SUB);
            tk.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(tk);
            TextView tvv = new TextView(this);
            tvv.setText(v);
            tvv.setTextSize(14);
            tvv.setTextColor(C_TEXT);
            row.addView(tvv);
            box.addView(row);
        }
        LinearLayout idRow = new LinearLayout(this);
        idRow.setOrientation(LinearLayout.HORIZONTAL);
        idRow.setPadding(0, dp(6), 0, dp(6));
        TextView ik = new TextView(this);
        ik.setText("设备ID");
        ik.setTextSize(14);
        ik.setTextColor(C_SUB);
        ik.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        idRow.addView(ik);
        TextView iv = new TextView(this);
        iv.setText(curId);
        iv.setTextSize(13);
        iv.setTextColor(C_TEXT);
        idRow.addView(iv);
        box.addView(idRow);

        View div = new View(this);
        div.setBackgroundColor(C_LINE);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dlp.topMargin = dp(8);
        dlp.bottomMargin = dp(4);
        div.setLayoutParams(dlp);
        box.addView(div);

        box.addView(smallLabel("设备名称"));
        final EditText etName = new EditText(this);
        etName.setText(curName);
        etName.setTextSize(15);
        etName.setTextColor(C_TEXT);
        etName.setBackground(roundStroke(0xFFF5F7FB, 8, C_LINE, 1));
        etName.setPadding(dp(12), dp(10), dp(12), dp(10));
        etName.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(etName);

        showModal("设备信息", box, "关闭", "保存名称", new Runnable() {
            public void run() { doRename(etName.getText().toString()); }
        });
    }

    void doRename(final String newName) {
        if (newName == null || newName.trim().isEmpty()) { toast("名称不能为空"); return; }
        final String nm = newName.trim();
        if (nm.equals(curName)) return;
        toast("重命名中...");
        ex.execute(new Runnable() {
            public void run() {
                try {
                    JSONObject dev = new JSONObject();
                    dev.put("desc", nm);
                    dev.put("newDevice", false);
                    JSONObject body = new JSONObject();
                    body.put("device", dev);
                    java.util.HashMap<String, String> h = baseHeaders();
                    h.put("API_KEY", apiKey);
                    h.put("Content-Type", "application/json;charset=UTF-8");
                    Resp r = Http.put(BASE + "/espapi/cloud/json/devices/" + curId, body.toString(), h);
                    JSONObject j = new JSONObject(r.body);
                    if (j.optInt("resultCode", -1) == 0) {
                        toast("已重命名");
                        for (int i = 0; i < devices.length(); i++) {
                            JSONObject d = devices.optJSONObject(i);
                            if (d != null && curId.equals(devId(d))) d.put("desc", nm);
                        }
                        curName = nm;
                        reloadDevice(curId, nm);
                    } else {
                        toast("重命名失败: " + r.body);
                    }
                } catch (Exception e) {
                    toast("重命名异常: " + e);
                }
            }
        });
    }

    // ---------------- timers ----------------

    void fetchTimeTasks(final String id, final String switchName) {
        ex.execute(new Runnable() {
            public void run() {
                try {
                    java.util.HashMap<String, String> h = baseHeaders();
                    h.put("API_KEY", apiKey);
                    Resp r = Http.get(BASE + "/espapi/cloud/json/timeTask?deviceId=" + id, h);
                    JSONObject j = new JSONObject(r.body);
                    if (j.optInt("resultCode", -1) != 0) {
                        toast("定时读取失败: " + r.body);
                        return;
                    }
                    final JSONArray tasks = j.optJSONArray("timeTasks");
                    runOnUiThread(new Runnable() {
                        public void run() {
                            renderTimers(id, switchName, tasks);
                        }
                    });
                } catch (Exception e) {
                    toast("定时读取异常: " + e);
                }
            }
        });
    }

    static String[] dowNames = new String[]{"", "日", "一", "二", "三", "四", "五", "六"};

    String[] parseSchedule(JSONObject t) {
        String sch = t.optString("schedule");
        int type = t.optInt("scheduleType", 1);
        String[] f = sch.split(" ");
        String hm = "";
        String desc = sch;
        if (f.length >= 6) {
            try {
                hm = String.format("%02d:%02d", Integer.parseInt(f[2]), Integer.parseInt(f[1]));
            } catch (Exception e) { hm = ""; }
            if (type == 2) {
                desc = "倒计时 · " + f[4] + "月" + f[3] + "日 " + hm + " 执行";
            } else if (f.length == 7 && !"*".equals(f[6]) && !"?".equals(f[6])) {
                desc = "仅一次 · " + f[6] + "-" + f[4] + "-" + f[3];
            } else {
                String dow = f[5];
                if ("1,2,3,4,5,6,7".equals(dow) || "*".equals(dow) || "?".equals(dow)) {
                    desc = "每天";
                } else {
                    StringBuilder sb = new StringBuilder("每周 ");
                    for (String d : dow.split(",")) {
                        try {
                            int k = Integer.parseInt(d.trim());
                            if (k >= 1 && k <= 7) sb.append(dowNames[k]).append(" ");
                        } catch (Exception ignored) {}
                    }
                    desc = sb.toString().trim();
                }
            }
        }
        return new String[]{hm, desc};
    }

    void renderTimers(final String id, final String switchName, final JSONArray tasks) {
        timerBox.removeAllViews();
        if (tasks == null || tasks.length() == 0) {
            TextView tv = new TextView(this);
            tv.setText("暂无定时");
            tv.setTextSize(13);
            tv.setTextColor(0xCCFFFFFF);
            tv.setPadding(dp(4), dp(12), 0, 0);
            timerBox.addView(tv);
            return;
        }
        for (int i = 0; i < tasks.length(); i++) {
            final JSONObject t = tasks.optJSONObject(i);
            if (t == null) continue;
            final int taskId = t.optInt("id");
            String pv = "";
            JSONArray ps = t.optJSONArray("parameters");
            if (ps != null && ps.length() > 0) {
                JSONObject p0 = ps.optJSONObject(0);
                if (p0 != null) pv = p0.optString("value");
            }
            boolean actOn = "1".equals(pv);
            String[] sch = parseSchedule(t);
            final boolean enabled = t.optInt("status", 1) == 1;

            LinearLayout card = panel();
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = dp(10);
            card.setLayoutParams(llp);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(14), dp(10), dp(14));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView tvTime = new TextView(this);
            tvTime.setText(sch[0].isEmpty() ? sch[1] : sch[0]);
            tvTime.setTextSize(19);
            tvTime.setTypeface(Typeface.DEFAULT_BOLD);
            tvTime.setTextColor(enabled ? C_TEXT : 0xFFAEB4BE);
            col.addView(tvTime);
            TextView tvDesc = new TextView(this);
            tvDesc.setText(sch[1] + " · " + (actOn ? "打开设备" : "关闭设备"));
            tvDesc.setTextSize(12);
            tvDesc.setTextColor(C_SUB);
            tvDesc.setPadding(0, dp(2), 0, 0);
            col.addView(tvDesc);
            row.addView(col);

            TextView toggle = textButton(enabled ? "已启用" : "已停用", enabled ? C_PRIMARY : C_SUB, 13);
            toggle.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!clickOk()) return;
                    setTaskStatus(id, switchName, t, enabled ? 2 : 1);
                }
            });
            row.addView(toggle);

            LinearLayout delWrap = new LinearLayout(this);
            delWrap.setGravity(Gravity.CENTER);
            delWrap.setPadding(dp(10), dp(8), dp(10), dp(8));
            delWrap.setClickable(true);
            delWrap.addView(icon(8, C_RED, 14));
            delWrap.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!clickOk()) return;
                    confirmDelete(id, switchName, taskId);
                }
            });
            row.addView(delWrap);

            card.addView(row);
            timerBox.addView(card);
        }
    }

    void setTaskStatus(final String devId, final String switchName, JSONObject task, final int st) {
        toast("更新定时...");
        try {
            final JSONObject body = new JSONObject(task.toString());
            body.put("status", st);
            final int taskId = task.optInt("id");
            ex.execute(new Runnable() {
                public void run() {
                    try {
                        java.util.HashMap<String, String> h = baseHeaders();
                        h.put("API_KEY", apiKey);
                        Resp r = Http.put(BASE + "/espapi/cloud/json/timeTask/" + taskId, body.toString(), h);
                        JSONObject j = new JSONObject(r.body);
                        if (j.optInt("resultCode", -1) == 0) toast("定时已" + (st == 1 ? "启用" : "停用"));
                        else toast("操作失败: " + r.body);
                        fetchTimeTasks(devId, switchName);
                    } catch (Exception e) { toast("操作异常: " + e); }
                }
            });
        } catch (Exception e) { toast("操作异常: " + e); }
    }

    void confirmDelete(final String devId, final String switchName, final int taskId) {
        TextView msg = new TextView(this);
        msg.setText("确定删除这条定时任务吗？");
        msg.setTextSize(14);
        msg.setTextColor(C_TEXT);
        msg.setPadding(0, dp(4), 0, dp(4));
        showModal("删除定时", msg, "取消", "删除", new Runnable() {
            public void run() {
                ex.execute(new Runnable() {
                    public void run() {
                        try {
                            java.util.HashMap<String, String> h = baseHeaders();
                            h.put("API_KEY", apiKey);
                            Resp r = Http.delete(BASE + "/espapi/cloud/json/timeTask/" + taskId, h);
                            JSONObject j = new JSONObject(r.body);
                            if (j.optInt("resultCode", -1) == 0) toast("已删除");
                            else toast("删除失败: " + r.body);
                            fetchTimeTasks(devId, switchName);
                        } catch (Exception e) { toast("删除异常: " + e); }
                    }
                });
            }
        });
    }

    EditText numField(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});
        e.setText(value);
        e.setTextSize(20);
        e.setGravity(Gravity.CENTER);
        e.setTextColor(C_TEXT);
        e.setHintTextColor(0xFFA9AFB8);
        e.setBackground(roundStroke(0xFFF5F7FB, 8, C_LINE, 1));
        e.setPadding(dp(8), dp(10), dp(8), dp(10));
        return e;
    }

    void showAddTimerDialog(final String devId, final String switchName) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        box.addView(smallLabel("执行动作"));
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView btnOn = segButton("打开", true);
        btnOn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final TextView btnOff = segButton("关闭", false);
        LinearLayout.LayoutParams offlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        offlp.leftMargin = dp(8);
        btnOff.setLayoutParams(offlp);
        actRow.addView(btnOn);
        actRow.addView(btnOff);
        box.addView(actRow);
        final boolean[] actOn = new boolean[]{true};
        btnOn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                actOn[0] = true;
                styleSeg(btnOn, true); styleSeg(btnOff, false);
            }
        });
        btnOff.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                actOn[0] = false;
                styleSeg(btnOn, false); styleSeg(btnOff, true);
            }
        });

        box.addView(smallLabel("时间"));
        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        Calendar now = Calendar.getInstance();
        final EditText etHour = numField("时", String.format("%02d", now.get(Calendar.HOUR_OF_DAY)));
        etHour.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        timeRow.addView(etHour);
        TextView colon = new TextView(this);
        colon.setText(":");
        colon.setTextSize(20);
        colon.setTextColor(C_TEXT);
        colon.setPadding(dp(10), 0, dp(10), 0);
        timeRow.addView(colon);
        final EditText etMinute = numField("分", String.format("%02d", now.get(Calendar.MINUTE)));
        etMinute.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        timeRow.addView(etMinute);
        box.addView(timeRow);

        box.addView(smallLabel("重复（不选则仅执行一次）"));
        final TextView[] dayBtns = new TextView[7];
        final boolean[] daySel = new boolean[7];
        LinearLayout dayRow = new LinearLayout(this);
        dayRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 7; i++) {
            final int idx = i;
            dayBtns[i] = segButton(dowNames[i + 1], false);
            dayBtns[i].setPadding(0, dp(8), 0, dp(8));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) dlp.leftMargin = dp(4);
            dayBtns[i].setLayoutParams(dlp);
            dayBtns[i].setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    daySel[idx] = !daySel[idx];
                    styleSeg(dayBtns[idx], daySel[idx]);
                }
            });
            dayRow.addView(dayBtns[i]);
        }
        box.addView(dayRow);

        showModal("添加定时", box, "取消", "保存", new Runnable() {
            public void run() {
                int hh, mm;
                try {
                    hh = Integer.parseInt(etHour.getText().toString().trim());
                    mm = Integer.parseInt(etMinute.getText().toString().trim());
                } catch (Exception e) {
                    toast("时间格式不正确");
                    return;
                }
                if (hh < 0 || hh > 23 || mm < 0 || mm > 59) { toast("时间超出范围"); return; }
                StringBuilder dow = new StringBuilder();
                for (int i = 0; i < 7; i++) {
                    if (daySel[i]) {
                        if (dow.length() > 0) dow.append(",");
                        dow.append(i + 1);
                    }
                }
                String schedule;
                if (dow.length() == 0) {
                    Calendar c = Calendar.getInstance();
                    c.set(Calendar.HOUR_OF_DAY, hh);
                    c.set(Calendar.MINUTE, mm);
                    c.set(Calendar.SECOND, 0);
                    if (c.getTimeInMillis() <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1);
                    schedule = String.format("0 %d %d %d %d ? %d", mm, hh, c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR));
                } else {
                    schedule = String.format("0 %d %d ? * %s", mm, hh, dow.toString());
                }
                createTask(devId, switchName, 1, schedule, actOn[0] ? "1" : "0");
            }
        });
    }

    void showCountdownDialog(final String devId, final String switchName) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        box.addView(smallLabel("分钟"));
        final EditText etMin = new EditText(this);
        etMin.setHint("分钟数");
        etMin.setInputType(InputType.TYPE_CLASS_NUMBER);
        etMin.setText("5");
        etMin.setTextSize(15);
        etMin.setTextColor(C_TEXT);
        etMin.setHintTextColor(0xFFA9AFB8);
        etMin.setBackground(roundStroke(0xFFF5F7FB, 8, C_LINE, 1));
        etMin.setPadding(dp(12), dp(11), dp(12), dp(11));
        box.addView(etMin);

        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.topMargin = dp(10);
        quick.setLayoutParams(qlp);
        final int[] presets = new int[]{5, 15, 30, 60};
        for (int i = 0; i < presets.length; i++) {
            final int v = presets[i];
            TextView q = outlineButton(v + " 分钟");
            q.setTextSize(13);
            q.setPadding(dp(4), dp(8), dp(4), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) lp.leftMargin = dp(6);
            q.setLayoutParams(lp);
            q.setOnClickListener(new View.OnClickListener() {
                public void onClick(View view) { etMin.setText(String.valueOf(v)); }
            });
            quick.addView(q);
        }
        box.addView(quick);

        box.addView(smallLabel("倒计时结束后"));
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView btnOn = segButton("打开设备", false);
        btnOn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final TextView btnOff = segButton("关闭设备", true);
        LinearLayout.LayoutParams offlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        offlp.leftMargin = dp(8);
        btnOff.setLayoutParams(offlp);
        actRow.addView(btnOn);
        actRow.addView(btnOff);
        box.addView(actRow);
        final boolean[] actOn = new boolean[]{false};
        btnOn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                actOn[0] = true;
                styleSeg(btnOn, true); styleSeg(btnOff, false);
            }
        });
        btnOff.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                actOn[0] = false;
                styleSeg(btnOn, false); styleSeg(btnOff, true);
            }
        });

        showModal("倒计时", box, "取消", "开始", new Runnable() {
            public void run() {
                int min = 5;
                try { min = Integer.parseInt(etMin.getText().toString().trim()); } catch (Exception e) {}
                if (min <= 0) min = 1;
                Calendar c = Calendar.getInstance();
                c.add(Calendar.MINUTE, min);
                String schedule = String.format("%d %d %d %d %d ? %d",
                        c.get(Calendar.SECOND), c.get(Calendar.MINUTE), c.get(Calendar.HOUR_OF_DAY),
                        c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR));
                createTask(devId, switchName, 2, schedule, actOn[0] ? "1" : "0");
            }
        });
    }

    void createTask(final String devId, final String switchName, final int scheduleType, final String schedule, final String value) {
        toast("创建任务...");
        ex.execute(new Runnable() {
            public void run() {
                try {
                    JSONObject p = new JSONObject();
                    p.put("name", switchName);
                    p.put("value", value);
                    JSONArray ps = new JSONArray();
                    ps.put(p);
                    JSONObject body = new JSONObject();
                    body.put("deviceId", devId);
                    body.put("name", "on");
                    body.put("scheduleType", scheduleType);
                    body.put("status", 1);
                    body.put("schedule", schedule);
                    body.put("taskType", 1);
                    body.put("parameters", ps);
                    java.util.HashMap<String, String> h = baseHeaders();
                    h.put("API_KEY", apiKey);
                    Resp r = Http.postJson(BASE + "/espapi/cloud/json/timeTask", body.toString(), h);
                    JSONObject j = new JSONObject(r.body);
                    if (j.optInt("resultCode", -1) == 0) toast("任务已创建");
                    else toast("创建失败: " + r.body);
                    fetchTimeTasks(devId, switchName);
                } catch (Exception e) {
                    toast("创建异常: " + e);
                }
            }
        });
    }

    // ---------------- control ----------------

    void sendControl(final String id, final String pname, final String content, final String devName, final TextView st, final TextView btn, final boolean isLock, final boolean prevOn) {
        toast("发送控制指令...");
        ex.execute(new Runnable() {
            public void run() {
                try {
                    JSONObject p = new JSONObject();
                    p.put("name", pname);
                    p.put("content", content);
                    JSONArray arr = new JSONArray();
                    arr.put(p);
                    JSONObject params = new JSONObject();
                    params.put("param", arr);
                    JSONObject body = new JSONObject();
                    body.put("parameters", params);
                    body.put("deviceId", id);
                    java.util.HashMap<String, String> h = baseHeaders();
                    h.put("API_KEY", apiKey);
                    h.put("Content-Type", "application/json;charset=UTF-8");
                    Resp r = Http.put(BASE + "/espapi/cloud/json/devices/" + id + "/parameters", body.toString(), h);
                    JSONObject j = new JSONObject(r.body);
                    if (j.optInt("resultCode", -1) == 0) {
                        toast("已" + ("1".equals(content) ? "打开" : "关闭"));
                        handler.postDelayed(new Runnable() {
                            public void run() { reloadDevice(id, devName); }
                        }, 900);
                    } else {
                        toast("控制失败: " + r.body);
                        runOnUiThread(new Runnable() { public void run() { applyCtrlUi(st, btn, isLock, prevOn); } });
                        reloadDevice(id, devName);
                    }
                } catch (Exception e) {
                    toast("控制异常: " + e);
                    runOnUiThread(new Runnable() { public void run() { applyCtrlUi(st, btn, isLock, prevOn); } });
                    reloadDevice(id, devName);
                }
            }
        });
    }

    void reloadDevice(final String id, final String name) {
        ex.execute(new Runnable() {
            public void run() {
                try {
                    java.util.HashMap<String, String> h = baseHeaders();
                    h.put("API_KEY", apiKey);
                    Resp r = Http.get(BASE + "/espapi/v3/cloud/json/family/devices/parameters/get?deviceId=" + id, h);
                    JSONObject j = new JSONObject(r.body);
                    if (j.optInt("resultCode", -1) != 0) return;
                    JSONArray ds = j.optJSONArray("devices");
                    JSONObject dev = (ds != null && ds.length() > 0) ? ds.optJSONObject(0) : null;
                    JSONArray ps = dev != null ? dev.optJSONArray("parameters") : null;
                    parseParamsAndShow(name, id, ps);
                } catch (Exception e) {
                    toast("刷新异常: " + e);
                }
            }
        });
    }

    // ---------------- helpers ----------------

    java.util.HashMap<String, String> baseHeaders() {
        java.util.HashMap<String, String> h = new java.util.HashMap<String, String>();
        h.put("User-Agent", UA);
        h.put("version", VER);
        h.put("OS", "2");
        h.put("OSVersion", "12");
        h.put("language", "zh");
        h.put("HjqAppCategory", "Phone");
        h.put("phoneNumber", phone);
        h.put("seqId", "HJQA_" + phone + "_" + System.currentTimeMillis());
        if (!jsessionid.isEmpty()) {
            h.put("Cookie", "JSESSIONID=" + jsessionid);
            h.put("JSESSIONID", jsessionid);
        }
        return h;
    }

    String findCookie(Resp r, String key) {
        for (int i = 0; i < r.headers.size(); i++) {
            String line = r.headers.get(i);
            int idx = line.indexOf(key + "=");
            if (idx >= 0) {
                String v = line.substring(idx + key.length() + 1);
                int semi = v.indexOf(';');
                if (semi >= 0) v = v.substring(0, semi);
                return v.trim();
            }
        }
        return "";
    }

    static String md5(String s) throws Exception {
        return hex(MessageDigest.getInstance("MD5").digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    static String sha1(String s) throws Exception {
        return hex(MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }

    static String aesHex(String s) throws Exception {
        byte[] key = "CMc c hY1343CLKEBZ".getBytes(StandardCharsets.UTF_8);
        Cipher c = Cipher.getInstance("AES/ECB/PKCS5Padding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"));
        return hex(c.doFinal(s.getBytes(StandardCharsets.UTF_8))).toUpperCase();
    }

    // ---------------- http ----------------

    static class Resp {
        int code;
        String body = "";
        List<String> headers = new ArrayList<String>();
    }

    static class Http {
        static Resp get(String url, java.util.Map<String, String> headers) throws Exception {
            return request("GET", url, null, headers);
        }
        static Resp postJson(String url, String body, java.util.Map<String, String> headers) throws Exception {
            return request("POST", url, body, headers);
        }
        static Resp put(String url, String body, java.util.Map<String, String> headers) throws Exception {
            return request("PUT", url, body, headers);
        }
        static Resp delete(String url, java.util.Map<String, String> headers) throws Exception {
            return request("DELETE", url, null, headers);
        }
        static Resp request(String method, String url, String body, java.util.Map<String, String> headers) throws Exception {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            if (headers != null) {
                for (java.util.Map.Entry<String, String> e : headers.entrySet()) {
                    conn.setRequestProperty(e.getKey(), e.getValue());
                }
            }
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json;charset=UTF-8");
                byte[] out = body.getBytes(StandardCharsets.UTF_8);
                conn.setFixedLengthStreamingMode(out.length);
                OutputStream os = conn.getOutputStream();
                os.write(out);
                os.close();
            }
            Resp r = new Resp();
            r.code = conn.getResponseCode();
            InputStream is = r.code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (is != null) {
                BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
                r.body = sb.toString();
            }
            java.util.Map<String, List<String>> hd = conn.getHeaderFields();
            if (hd != null) {
                for (java.util.Map.Entry<String, List<String>> e : hd.entrySet()) {
                    if (e.getKey() != null && e.getKey().equalsIgnoreCase("Set-Cookie") && e.getValue() != null) {
                        r.headers.addAll(e.getValue());
                    }
                }
            }
            conn.disconnect();
            return r;
        }
    }
}
