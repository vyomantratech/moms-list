package com.vyomantra.momslist;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.widget.*;

/** Shared visual primitives for the native phone UI. No icon font or network resources. */
abstract class ShoppingUi extends Activity {
    int GREEN=0xff096451, INK=0xff16332d, SOFT=0xffdff3e9,
        PAPER=0xfff7f8f4, GOLD=0xffffedc7, MUTED=0xff556b66, WHITE=Color.WHITE,
        EDGE=0xffdbe4de, DANGER=0xffb13632, WASH=0xffebf3ee;
    boolean dark,berry;
    int BANNER=0xff08644f, ACCENT=0xff0b896b;
    final int SUN=0xffffb72c, NIGHT=0xff301c16, SNOW=0xfffffaf7;
    void brand(boolean red){
        berry=red;
        if(!red)return;
        BANNER=0xffab1036; ACCENT=0xffdb194b;
        PAPER=dark?0xff1d0e14:0xfffff7f4; WHITE=dark?0xff301a23:0xffffffff;
        INK=dark?0xfffff4f6:0xff36131e; GREEN=dark?0xffff94ac:0xffa90e37;
        SOFT=dark?0xff552033:0xffffe1e7; WASH=dark?0xff3a1e29:0xfffcecef;
        EDGE=dark?0xff57313c:0xffecd6de; MUTED=dark?0xffcfbac1:0xff72555e;
    }
    GradientDrawable curve(){
        GradientDrawable d=bg(PAPER,0);float r=dp(30);
        d.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});return d;
    }
    TextView heavy(TextView t){
        t.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));
        t.setLetterSpacing(-.025f);return t;
    }

    boolean motion(){
        ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
        if(am!=null&&am.isLowRamDevice())return false;
        if(android.os.Build.VERSION.SDK_INT>=26)return android.animation.ValueAnimator.areAnimatorsEnabled();
        return android.provider.Settings.Global.getFloat(getContentResolver(),"animator_duration_scale",1)>0;
    }
    GradientDrawable glass(int color,int radius){
        if(!motion())return border(color,EDGE,radius);
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{
            (color&0xffffff)|0xf9000000,(color&0xffffff)|0xc8000000,(WASH&0xffffff)|0xe8000000});
        d.setCornerRadius(dp(radius));d.setStroke(Math.max(1,dp(1)),dark?0x32ddfff0:0xccffffff);return d;
    }
    void resetMotion(View v){
        v.animate().cancel();v.setTranslationX(0);v.setTranslationY(0);v.setAlpha(1);
    }
    void enterPage(View v,int direction){
        resetMotion(v);if(!motion())return;
        v.setTranslationX(dp(12)*direction);v.setTranslationY(direction==0?dp(5):0);v.setAlpha(.86f);
        v.animate().translationX(0).translationY(0).alpha(1).setDuration(240)
            .setInterpolator(new android.view.animation.PathInterpolator(.2f,.8f,.2f,1f)).start();
    }
    void pop(View v){
        resetMotion(v);if(!motion())return;
        v.setTranslationY(dp(5));v.setAlpha(.82f);
        v.animate().translationY(0).alpha(1).setDuration(220)
            .setInterpolator(new android.view.animation.PathInterpolator(.2f,.8f,.2f,1f)).start();
    }
    static final class ArcCaption extends View {
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path arc=new Path();
        ArcCaption(ShoppingUi a){
            super(a);ink.setColor(a.GREEN);ink.setTextSize(a.dp(11));ink.setTextAlign(Paint.Align.CENTER);
            ink.setTypeface(Typeface.DEFAULT_BOLD);ink.setLetterSpacing(.14f);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){
            arc.reset();arc.moveTo(0,h*.2f);arc.quadTo(w*.5f,h*1.2f,w,h*.2f);
        }
        @Override protected void onDraw(Canvas c){c.drawTextOnPath("SHOP  TOGETHER",arc,0,0,ink);}
    }
    void palette(){
        // Reset the complete base palette so changing Berry -> Green/Mint in
        // place does not retain any values from the previous color scheme.
        GREEN=0xff096451;INK=0xff16332d;SOFT=0xffdff3e9;
        PAPER=0xfff7f8f4;GOLD=0xffffedc7;MUTED=0xff556b66;WHITE=Color.WHITE;
        EDGE=0xffdbe4de;DANGER=0xffb13632;WASH=0xffebf3ee;
        BANNER=0xff08644f;ACCENT=0xff0b896b;
        if(dark){
            setTheme(android.R.style.Theme_Material_NoActionBar);
            PAPER=0xff0e1919; WHITE=0xff192827; INK=0xfff1f6ef; GREEN=0xff89e3bd;
            MUTED=0xffacc2bb; GOLD=0xff493c23; SOFT=0xff20453b;
            EDGE=0xff314541; DANGER=0xffffafa6; WASH=0xff1b302d;
        }
    }
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setCornerRadius(dp(radius)); d.setColor(color); return d;
    }
    LinearLayout line(boolean vertical){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    <T extends View> T put(LinearLayout l,T view,int gap,boolean fill){
        boolean vertical=l.getOrientation()==LinearLayout.VERTICAL;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(vertical?-1:fill?0:-2,-2,fill?1:0);
        if(vertical)p.topMargin=dp(gap); else p.setMarginStart(dp(gap));
        l.addView(view,p); return view;
    }
    TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this); t.setText(s); t.setTextColor(color);
        t.setTextSize(size); if(bold)t.setTypeface(Typeface.DEFAULT_BOLD); return t;
    }

    GradientDrawable border(int color,int stroke,int radius){
        GradientDrawable d=bg(color,radius);
        d.setStroke(Math.max(1,dp(1)),stroke);return d;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    void square(View v,int size){v.getLayoutParams().width=dp(size);v.getLayoutParams().height=dp(size);}
    void ripple(View v,Drawable d){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x257a9b8b),d,null));
    }
    LinearLayout card(LinearLayout parent,int gap,int padding){
        LinearLayout box=put(parent,line(true),gap,false);
        box.setBackground(border(WHITE,EDGE,20));pad(box,padding,padding);return box;
    }
    TextView centered(LinearLayout parent,String s,int size,int color,boolean bold,int gap){
        TextView text=put(parent,label(s,size,color,bold),gap,false);
        text.setGravity(Gravity.CENTER);return text;
    }
    TextView serif(TextView t){
        return heavy(t);
    }
    void rule(LinearLayout parent,int gap){
        View divider=put(parent,new View(this),gap,parent.getOrientation()==LinearLayout.HORIZONTAL);
        divider.setBackgroundColor(EDGE);divider.getLayoutParams().height=Math.max(1,dp(1));
    }
    Button button(String s,int color,View.OnClickListener action){
        Button b=new Button(this); b.setAllCaps(false); b.setText(s);
        b.setTextSize(15);b.setLetterSpacing(0);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setTextColor(color==GREEN?PAPER:color==GOLD?INK:GREEN);
        ripple(b,color==WHITE?border(WHITE,EDGE,14):bg(color,14));
        pad(b,13,9);b.setStateListAnimator(null);b.setElevation(0);
        b.setOnClickListener(action);return b;
    }
    Button link(String s,View.OnClickListener click){
        Button b=button(s,Color.TRANSPARENT,click);pad(b,6,2);b.setTextSize(14);return b;
    }
    // Keep Android's editing and accessibility semantics but replace its
    // floating validation bubble with our branded notice and field outline.
    private final class BrandInput extends EditText {
        private CharSequence error;
        private final Paint outline=new Paint(Paint.ANTI_ALIAS_FLAG);
        BrandInput(){super(ShoppingUi.this);}
        @Override public void setError(CharSequence value){setError(value,null);}
        @Override public void setError(CharSequence value,Drawable ignored){
            error=value;invalidate();
            if(value!=null){
                notice(value.toString());
                sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
            }
        }
        @Override public CharSequence getError(){return error;}
        @Override protected void onTextChanged(CharSequence text,int start,int before,int count){
            super.onTextChanged(text,start,before,count);
            if(error!=null){error=null;invalidate();}
        }
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(info);
            info.setContentInvalid(error!=null);
            if(error!=null)info.setError(error);
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            if(error!=null){
                outline.setColor(DANGER);outline.setStyle(Paint.Style.STROKE);outline.setStrokeWidth(dp(2));
                float inset=dp(1);
                // TextView scrolls its drawing canvas for long single-line input.
                c.drawRoundRect(getScrollX()+inset,getScrollY()+inset,getScrollX()+getWidth()-inset,getScrollY()+getHeight()-inset,dp(14),dp(14),outline);
            }
        }
    }
    EditText input(String hint,String value){
        EditText e=new BrandInput();
        e.setSingleLine();e.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);e.setHint(hint);
        e.setText(value);e.setTextSize(16);e.setTextColor(INK);e.setHintTextColor(MUTED);
        e.setContentDescription(hint);e.setMinHeight(dp(52));
        StateListDrawable box=new StateListDrawable();
        box.addState(new int[]{android.R.attr.state_focused},border(WHITE,GREEN,14));
        box.addState(new int[]{},border(WHITE,EDGE,14));e.setBackground(box);pad(e,14,10);
        return e;
    }
    void limit(EditText e,int max){e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});}
    void fieldLabel(LinearLayout p,String title){
        put(p,label(title,13,INK,true),14,false);
    }
    void keyboard(View v){
        if(v==null)return;
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(v.getWindowToken(),0);
        v.clearFocus();
    }
    void watch(EditText field,Runnable changed){
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable e){changed.run();}
        });
    }
    void doneKey(EditText e,Runnable action){
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        e.setOnEditorActionListener((v,id,event)->{
            if(event==null||event.getAction()==KeyEvent.ACTION_UP)action.run();
            return true;
        });
    }
    private static java.lang.ref.WeakReference<ShoppingUi> foreground=new java.lang.ref.WeakReference<>(null);
    private final java.util.ArrayList<BrandSheet> sheets=new java.util.ArrayList<>();
    private View noticeView;
    private final android.os.Handler noticeClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable expireNotice=()->hideNotice(true);
    @Override protected void onStart(){
        super.onStart();foreground=new java.lang.ref.WeakReference<>(this);
    }
    @Override protected void onStop(){
        if(foreground.get()==this)foreground.clear();
        hideNotice(false);super.onStop();
    }
    /** Used by a service only while its own application window is visible. */
    static boolean foregroundNotice(String message){
        ShoppingUi active=foreground.get();
        if(active==null||active.isFinishing()||active.isDestroyed())return false;
        active.runOnUiThread(()->{if(foreground.get()==active)active.notice(message);});
        return true;
    }
    private final class BrandSheet extends Dialog {
        final FrameLayout host=new FrameLayout(ShoppingUi.this);
        BrandSheet(){super(ShoppingUi.this);}
        @Override protected void onStart(){
            super.onStart();sheets.remove(this);sheets.add(this);
        }
        @Override protected void onStop(){
            if(noticeView!=null&&noticeView.getParent()==host)hideNotice(false);
            sheets.remove(this);super.onStop();
        }
    }
    Dialog topSheet(){
        for(int i=sheets.size()-1;i>=0;i--)if(sheets.get(i).isShowing())return sheets.get(i);
        return null;
    }
    private void hideNotice(boolean animate){
        noticeClock.removeCallbacks(expireNotice);
        View old=noticeView;noticeView=null;
        if(old==null)return;
        old.animate().cancel();
        Runnable remove=()->{if(old.getParent() instanceof ViewGroup)((ViewGroup)old.getParent()).removeView(old);};
        if(animate&&motion())old.animate().alpha(0).translationY(-dp(6)).setDuration(120).withEndAction(remove).start();
        else remove.run();
    }
    void notice(String message){
        if(message==null||message.trim().isEmpty())return;
        if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper()){
            runOnUiThread(()->notice(message));return;
        }
        if(isFinishing()||isDestroyed())return;
        hideNotice(false);
        Dialog modal=topSheet();
        View content=modal==null?findViewById(android.R.id.content):((BrandSheet)modal).host;
        if(!(content instanceof FrameLayout))return;
        FrameLayout host=(FrameLayout)content;
        TextView banner=label(message,14,SNOW,true);
        banner.setTag("moms_notice");banner.setBackground(border(BANNER,SUN,18));pad(banner,16,12);
        banner.setMinHeight(dp(48));banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        banner.setElevation(dp(9));banner.setClickable(false);
        FrameLayout.LayoutParams box=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        int inset=0;
        if(modal==null&&host.getRootWindowInsets()!=null){
            WindowInsets insets=host.getRootWindowInsets();
            // When targeting modern edge-to-edge Android, place notices
            // below status/cutout insets; avoid duplicating already consumed padding.
            if(android.os.Build.VERSION.SDK_INT>=30)inset=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()).top;
            else inset=insets.getSystemWindowInsetTop();
            int[] location=new int[2];host.getLocationOnScreen(location);inset=Math.max(0,inset-location[1]);
        }
        box.setMargins(dp(16),dp(10)+inset,dp(16),0);
        host.addView(banner,box);noticeView=banner;
        if(motion()){
            banner.setAlpha(0);banner.setTranslationY(-dp(8));
            banner.animate().alpha(1).translationY(0).setDuration(190)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        int duration=3500;
        if(android.os.Build.VERSION.SDK_INT>=29){
            android.view.accessibility.AccessibilityManager manager=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);
            if(manager!=null)duration=manager.getRecommendedTimeoutMillis(duration,android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT);
        }
        noticeClock.postDelayed(expireNotice,duration);
    }
    Dialog sheet(LinearLayout body){
        keyboard(getCurrentFocus());hideNotice(false);
        BrandSheet d=new BrandSheet();
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView holder=new ScrollView(this);
        holder.setBackground(bg(PAPER,28));holder.setClipToOutline(true);
        holder.setVerticalScrollBarEnabled(false);
        pad(body,20,18);
        body.setFocusableInTouchMode(true);holder.addView(body);body.requestFocus();
        FrameLayout.LayoutParams card=new FrameLayout.LayoutParams(-1,-2);
        card.setMargins(dp(10),0,dp(10),dp(10));
        d.host.addView(holder,card);d.setContentView(d.host);
        Window w=d.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.43f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        w.setGravity(Gravity.BOTTOM);w.setWindowAnimations(motion()?R.style.MomsSheetMotion:0);
        d.setCanceledOnTouchOutside(true);
        d.show();w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels,dp(540)),-2);
        return d;
    }
    /** A single confirmation design; callbacks distinguish cancel from dismissal. */
    interface DecisionAction {void accept(Dialog dialog);}
    Dialog decision(String title,String message,String negative,String positive,boolean destructive,
                    Runnable cancelled,DecisionAction accepted){
        LinearLayout panel=line(true);
        TextView heading=heavy(put(panel,label(title,22,INK,true),0,false));
        if(android.os.Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
        put(panel,label(message,15,MUTED,false),10,false);
        LinearLayout actions=put(panel,line(false),20,false);
        Dialog d=sheet(panel);
        d.setOnCancelListener(v->{if(cancelled!=null)cancelled.run();});
        put(actions,button(negative,WASH,v->d.cancel()),0,true).setTextColor(INK);
        Button yes=put(actions,button(positive,destructive?DANGER:GREEN,v->accepted.accept(d)),8,true);
        yes.setTextColor(destructive?(dark?PAPER:Color.WHITE):PAPER);
        return d;
    }
    ImageButton iconButton(String icon,String title,int color,View.OnClickListener action){
        ImageButton b=new ImageButton(this);b.setImageDrawable(symbol(icon,color,22));
        b.setContentDescription(title);b.setMinimumWidth(dp(48));b.setMinimumHeight(dp(48));
        pad(b,10,10);ripple(b,bg(Color.TRANSPARENT,24));b.setOnClickListener(action);return b;
    }
    void withIcon(TextView t,String icon,int color){
        t.setCompoundDrawables(symbol(icon,color,19),null,null,null);t.setCompoundDrawablePadding(dp(9));
    }
    // Simple line icons for controls only. Product artwork comes from the founder's manifest.
    Drawable symbol(String key,int color,int size){
        Drawable drawable=new Drawable(){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            void line(Canvas c,float... points){
                for(int i=2;i<points.length;i+=2)c.drawLine(points[i-2],points[i-1],points[i],points[i+1],p);
            }
            public void draw(Canvas c){
                Rect r=getBounds();c.save();c.translate(r.left,r.top);c.scale(r.width()/24f,r.height()/24f);
                p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeWidth(1.85f);p.setColor(color);
                switch(key){
                    case "lists":for(int y=5;y<20;y+=7){line(c,8,y,21,y);c.drawCircle(3,y,.5f,p);}break;
                    case "pause":line(c,8,5,8,19);line(c,16,5,16,19);break;
                    case "basket":
                        line(c,2,9,22,9,19,20,5,20,2,9);line(c,6,9,10,3);line(c,18,9,14,3);
                        line(c,10,13,10,16);line(c,14,13,14,16);break;
                    case "groups":
                        c.drawCircle(9,8,3.5f,p);c.drawArc(2,14,16,26,180,180,false,p);
                        c.drawArc(13,5,20,12,-75,150,false,p);c.drawArc(12,14,22,26,-75,75,false,p);break;
                    case "chat":c.drawRoundRect(3,4,21,18,5,5,p);line(c,6,18,5,22,11,18);line(c,8,9,16,9);line(c,8,13,13,13);break;
                    case "mic":case "muted":c.drawRoundRect(9,2,15,14,3,3,p);c.drawArc(5,5,19,18,0,180,false,p);line(c,12,18,12,22);line(c,8,22,16,22);if(key.equals("muted"))line(c,3,3,21,21);break;
                    case "play":c.drawCircle(12,12,10,p);line(c,10,8,16,12,10,16,10,8);break;
                    case "send":line(c,3,3,22,12,3,21,6,12,3,3);line(c,6,12,16,12);break;
                    case "voice":case "speaker":line(c,3,9,7,9,12,4,12,20,7,15,3,15,3,9);c.drawArc(11,6,21,18,-70,140,false,p);break;
                    case "end":case "call":
                        if(key.equals("end"))c.rotate(135,12,12);
                        line(c,4,3,8,3,10,8,7,10,14,17,16,14,21,16,21,20,17,21,11,18,6,13,3,7,4,3);break;
                    case "history":c.drawArc(3,3,21,21,-148,297,false,p);line(c,3,3,3,8,8,8);line(c,12,7,12,12,15,14);break;
                    case "profile":c.drawCircle(12,7.5f,4,p);c.drawArc(4,14,20,27,180,180,false,p);break;
                    case "search":c.drawCircle(10,10,6.8f,p);line(c,15,15,21,21);break;
                    case "more":p.setStyle(Paint.Style.FILL);for(int i=5;i<=19;i+=7)c.drawCircle(i,12,1.7f,p);break;
                    case "share":c.drawCircle(5,12,2.5f,p);c.drawCircle(18,5,2.5f,p);c.drawCircle(18,19,2.5f,p);line(c,7,11,16,6);line(c,7,13,16,18);break;
                    case "note":c.drawRoundRect(4,3,20,21,3,3,p);line(c,8,8,16,8);line(c,8,12,16,12);line(c,8,16,12,16);break;
                    case "photo":c.drawRoundRect(2,4,22,20,3,3,p);c.drawCircle(8,9,1.5f,p);line(c,3,18,9,13,12,16,17,11,22,16);break;
                    case "close":line(c,6,6,18,18);line(c,18,6,6,18);break;
                    case "edit":line(c,4,16,16,4,20,8,8,20,4,20,4,16);line(c,13,7,17,11);break;
                    case "trash":line(c,3,6,21,6);line(c,9,6,9,3,15,3,15,6);line(c,6,6,7,21,17,21,18,6);line(c,10,10,10,17);line(c,14,10,14,17);break;
                    case "eye":case "hidden":
                        c.drawArc(0,5,24,24,201,138,false,p);c.drawArc(0,0,24,19,21,138,false,p);c.drawCircle(12,12,3,p);
                        if(key.equals("hidden"))line(c,3,3,21,21);break;
                    case "language":c.drawCircle(12,12,9,p);c.drawOval(8,3,16,21,p);line(c,3,12,21,12);break;
                    case "moon":c.drawArc(3,3,21,21,10,250,false,p);c.drawArc(10,0,24,14,105,141,false,p);break;
                    case "lock":c.drawRoundRect(5,10,19,21,2,2,p);c.drawArc(8,3,16,15,180,180,false,p);line(c,12,14,12,17);break;
                    case "bell":line(c,3,18,21,18,19,15,19,10);c.drawArc(5,3,19,17,180,180,false,p);line(c,5,10,5,15,3,18);line(c,10,21,14,21);break;
                    case "picked":
                        p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,11,p);
                        p.setColor(PAPER);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f);
                        line(c,7,12,11,16,17,9);break;
                    case "unpicked":c.drawCircle(12,12,10,p);break;
                    case "down":line(c,6,9,12,15,18,9);break;
                    case "check":line(c,4,12,10,18,20,6);break;
                    case "next":line(c,9,6,15,12,9,18);break;
                    case "previous":line(c,15,6,9,12,15,18);break;
                    case "back":line(c,10,5,3,12,10,19);line(c,3,12,21,12);break;
                    case "plus":line(c,5,12,19,12);line(c,12,5,12,19);break;
                    case "undo":line(c,9,5,3,11,9,17);line(c,3,11,15,11);c.drawArc(9,11,21,23,-90,110,false,p);break;
                    case "google":
                        p.setStrokeCap(Paint.Cap.BUTT);p.setStrokeWidth(4);
                        int[] colors={0xff4285f4,0xff34a853,0xfffbbc05,0xffea4335};
                        int[] from={-2,47,154,206,315};
                        for(int j=0;j<4;j++){p.setColor(colors[j]);c.drawArc(3,3,21,21,from[j],from[j+1]-from[j],false,p);}
                        p.setColor(colors[0]);line(c,12,12,23,12);break;
                }
                c.restore();
            }
            public int getIntrinsicWidth(){return dp(size);}
            public int getIntrinsicHeight(){return dp(size);}
            public void setAlpha(int alpha){p.setAlpha(alpha);}
            public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
            public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        };
        drawable.setBounds(0,0,dp(size),dp(size));return drawable;
    }
}
