package com.anka.teklif;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Consumer;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.text.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import static com.anka.teklif.Store.*;

/**
 * SINGLE UI SOURCE OF TRUTH.
 * Theme, typography, gradients, icons, layout primitives, all screen composition,
 * navigation, and the printable PDF layout are authored here. No screen XML.
 */
final class AnkaUi {
    // Design tokens: modify these to restyle all screens together.
    final int BG, BLUE;
    static final int SURFACE=0xff0a1521, SURFACE_TOP=0xff0f1c29,
        BORDER=0xff1b2d3e, BLUE_DARK=0xff0050df,
        TEXT=0xfff6f7fb, MUTED=0xffc2cbd6, GREEN=0xff29e88b, PURPLE=0xffbe84fb,
        GOLD=0xffffca49, NAVY=0xff08316a, WHITE=0xffffffff, PAPER=0xfff4f5f9;
    static final int RADIUS=12, SPACE=14;
    static final String FONT="sans-serif";
    private final Map<String,Bitmap> referenceArt=new HashMap<>();
    private LinearLayout headerRow;
    private Dialog activePanel;
    private TextView panelNotice;
    private View transientNotice;
    private boolean productSearchOpen=true;
    private final Catalog remoteCatalog;
    private Catalog.Snapshot catalogSnapshot;
    private boolean catalogBusy=false,catalogAttempted=false;
    private String catalogError="";
    private Runnable catalogRedraw;
    private static final int CATALOG_PAGE=24;
    private int catalogLimit=CATALOG_PAGE;
    private long reportFrom=0,reportUntil=Long.MAX_VALUE;
    private final Activity a; private final Store data;
    private LinearLayout root, body;
    private String screen="home", productCategory="Tümü", wizardCategory="Tümü", quoteFilter="Tümü", reportRange="Bu Ay";
    private String cameraSubcategory="Tümü",wizardCameraSubcategory="Tümü";
    private int step=0;
    private Quote draft,selected;
    private EditText wizardName,wizardPhone,wizardAddress,wizardDiscount,wizardVat,wizardValidity,wizardNotes;
    private boolean editing=false;
    AnkaUi(Activity a, Store data){this.a=a;this.data=data;this.remoteCatalog=new Catalog(a);this.BG=a.getColor(R.color.anka_background);this.BLUE=a.getColor(R.color.anka_accent);loadReferenceArt();}
    void start(){a.getWindow().setStatusBarColor(BG);a.getWindow().setNavigationBarColor(BG);home();}
    boolean back(){
        hideKeyboard();
        switch(screen){
            case "home":return false;
            case "wizard": if(step>0){collectStep(false);step--;wizard();}else confirm("Tekliften çıkılsın mı?","Kaydedilmemiş değişiklikler silinir.",()->{if(editing&&selected!=null)detail(selected);else home();});break;
            case "pdf":detail(selected);break;
            case "detail":quotes();break;
            case "productEdit":products();break;
            case "customerEdit":customers();break;
            default:home();
        }
        return true;
    }
    // Native density-independent units: portrait height must never stretch cards or glyphs.
    private int dp(float v){return Math.round(v*a.getResources().getDisplayMetrics().density);}
    private void loadReferenceArt(){
        try(BufferedReader in=new BufferedReader(new InputStreamReader(a.getAssets().open("reference_art.txt"),java.nio.charset.StandardCharsets.UTF_8))){
            String entry;while((entry=in.readLine())!=null){int split=entry.indexOf('=');if(split<1)continue;String key=entry.substring(0,split);if(!key.startsWith("product_")&&!key.startsWith("wizard_"))continue;byte[] bytes=android.util.Base64.decode(entry.substring(split+1),android.util.Base64.DEFAULT);Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bitmap!=null)referenceArt.put(key,bitmap);}
        }catch(IOException ex){throw new IllegalStateException("ANKA tasarım varlıkları eksik",ex);}
    }
    private ImageView artwork(String name){ImageView image=new ImageView(a);image.setImageBitmap(referenceArt.get(name));image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return image;}
    private android.graphics.drawable.Drawable mark(int tint){android.graphics.drawable.Drawable v=a.getDrawable(R.drawable.anka_mark).mutate();v.setTint(tint);return v;}
    private void paintMark(Canvas canvas,float x,float y,float w,float h,int color){android.graphics.drawable.Drawable v=mark(color);v.setBounds(Math.round(x),Math.round(y),Math.round(x+w),Math.round(y+h));v.draw(canvas);}
    private class HeroWaves extends View {
        HeroWaves(){super(a);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas canvas){float w=getWidth(),h=getHeight();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0,0,0,h,new int[]{BG,0xff051321,0xff052c58},new float[]{0,.46f,1},Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,p);p.setShader(null);
            waves(canvas,w,h,false);
        }
    }
    // This is the only decorative wave geometry, used on the home and PDF.
    private void waves(Canvas c,float w,float h,boolean paper){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);Path path=new Path();
        p.setShader(new LinearGradient(0,h*.30f,w,h,0xff063064,0xff0955ac,Shader.TileMode.CLAMP));
        path.moveTo(0,h*.51f);path.cubicTo(w*.27f,h*.57f,w*.39f,h*1.06f,w*.64f,h*.84f);path.cubicTo(w*.79f,h*.69f,w*.88f,h*.52f,w,h*.40f);path.lineTo(w,h);path.lineTo(0,h);path.close();c.drawPath(path,p);
        p.setShader(new LinearGradient(0,h,w,h*.32f,0xff0864d1,0xff1596ff,Shader.TileMode.CLAMP));path.reset();
        path.moveTo(0,h*.80f);path.cubicTo(w*.23f,h*.48f,w*.39f,h*1.10f,w*.65f,h*.89f);path.cubicTo(w*.82f,h*.75f,w*.88f,h*.55f,w,h*.51f);path.lineTo(w,h*.66f);path.cubicTo(w*.80f,h*.73f,w*.72f,h*1.07f,w*.49f,h*.95f);path.cubicTo(w*.30f,h*.86f,w*.16f,h*.73f,0,h*.90f);path.close();c.drawPath(path,p);
        p.setShader(null);p.setColor(paper?0xff07356d:BG);path.reset();path.moveTo(0,h*.93f);path.cubicTo(w*.26f,h*.93f,w*.34f,h*1.08f,w*.62f,h*.94f);path.cubicTo(w*.82f,h*.84f,w*.93f,h*.94f,w,h*.95f);path.lineTo(w,h);path.lineTo(0,h);path.close();c.drawPath(path,p);
    }
    private LinearLayout column(){LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private LinearLayout paddedColumn(){LinearLayout v=column();v.setPadding(dp(SPACE),dp(SPACE),dp(SPACE),dp(SPACE));return v;}
    private GradientDrawable shape(int from,int to,int radius,boolean border){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{from,to});
        d.setCornerRadius(dp(radius));if(border)d.setStroke(dp(1),BORDER);return d;
    }
    private void card(LinearLayout v){v.setBackground(shape(SURFACE_TOP,SURFACE,RADIUS,true));v.setPadding(dp(10),dp(10),dp(10),dp(10));}
    private void ripple(View v,boolean primary,int rad){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35ffffff),shape(primary?BLUE:SURFACE_TOP,primary?BLUE_DARK:SURFACE,rad,!primary),null));
    }
    private TextView text(String value,float size,int color,boolean bold){
        TextView t=new TextView(a);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setFontFeatureSettings("tnum");
        t.setTypeface(Typeface.create(FONT,bold?Typeface.BOLD:Typeface.NORMAL));t.setIncludeFontPadding(false);t.setLineSpacing(dp(1),1);return t;
    }
    private TextView title(String value){return text(value,19,TEXT,true);}
    private void add(LinearLayout parent,View child){parent.addView(child,new LinearLayout.LayoutParams(-1,-2));}
    private void gap(LinearLayout parent,int value){View v=new View(a);parent.addView(v,new LinearLayout.LayoutParams(parent.getOrientation()==LinearLayout.HORIZONTAL?dp(value):1,parent.getOrientation()==LinearLayout.VERTICAL?dp(value):1));}
    private void line(LinearLayout parent){View v=new View(a);v.setBackgroundColor(BORDER);parent.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void weight(LinearLayout row,View child){row.addView(child,new LinearLayout.LayoutParams(0,-2,1));}
    private void click(View v,Runnable run){v.setOnClickListener(x->run.run());v.setClickable(true);v.setFocusable(true);}
    private void pad(View v,int h,int vert){v.setPadding(dp(h),dp(vert),dp(h),dp(vert));}
    private View button(String label,String icon,boolean primary,Runnable action){
        LinearLayout box=row();box.setGravity(Gravity.CENTER);ripple(box,primary,12);pad(box,12,9);box.setMinimumHeight(dp(44));
        if(icon!=null&&!"next".equals(icon)){box.addView(new Glyph(icon,primary?WHITE:BLUE),new LinearLayout.LayoutParams(dp(20),dp(20)));gap(box,7);}
        TextView t=text(label,14,TEXT,true);t.setGravity(Gravity.CENTER);box.addView(t,new LinearLayout.LayoutParams(-2,-2));if("next".equals(icon)){gap(box,7);box.addView(new Glyph(icon,primary?WHITE:BLUE),new LinearLayout.LayoutParams(dp(20),dp(20)));}click(box,action);box.setContentDescription(label);return box;
    }
    private View square(String icon,String desc,Runnable action){
        LinearLayout b=row();b.setGravity(Gravity.CENTER);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff),null,shape(WHITE,WHITE,12,false)));b.addView(new Glyph(icon,TEXT),new LinearLayout.LayoutParams(dp(22),dp(22)));b.setContentDescription(desc);click(b,action);return b;
    }
    private void begin(String key,String header){
        screen=key;catalogRedraw=null;catalogLimit=CATALOG_PAGE;root=column();root.setBackgroundColor(BG);root.setFitsSystemWindows(false);headerRow=null;
        a.setContentView(root);
        if(header!=null){headerRow=row();pad(headerRow,12,3);headerRow.setMinimumHeight(dp(50));headerRow.addView(square("back","Geri",()->back()),new LinearLayout.LayoutParams(dp(42),dp(44)));gap(headerRow,7);weight(headerRow,title(header));add(root,headerRow);}
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        body=column();body.setPadding(dp(SPACE),dp(4),dp(SPACE),dp(12));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void headerAction(String icon,String desc,Runnable action){if(headerRow!=null)headerRow.addView(square(icon,desc,action),new LinearLayout.LayoutParams(dp(42),dp(44)));}
    private void floatingAdd(String label,Runnable action){LinearLayout f=row();f.setGravity(Gravity.END);pad(f,16,10);TextView plus=text("+",29,WHITE,false);plus.setGravity(Gravity.CENTER);ripple(plus,true,40);plus.setContentDescription(label);click(plus,action);f.addView(plus,new LinearLayout.LayoutParams(dp(50),dp(50)));add(root,f);}
    private void footer(View v){LinearLayout f=column();f.setPadding(dp(SPACE),dp(6),dp(SPACE),dp(10));f.setBackgroundColor(BG);add(f,v);add(root,f);}
    private void section(String title){gap(body,8);add(body,text(title,18,TEXT,true));gap(body,10);}
    private View empty(String message,String action,Runnable run){LinearLayout b=column();card(b);b.setGravity(Gravity.CENTER);add(b,text(message,15,MUTED,false));if(run!=null){gap(b,14);add(b,button(action,"plus",true,run));}return b;}
    private void hideKeyboard(){View v=a.getCurrentFocus();if(v!=null){((InputMethodManager)a.getSystemService(Activity.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(),0);v.clearFocus();}}
    // Single owned-popup component: options, forms, confirmations, date selection and messages.
    private void toast(String message){
        if(activePanel!=null&&activePanel.isShowing()&&panelNotice!=null){panelNotice.setText(message);panelNotice.setVisibility(View.VISIBLE);return;}
        View parent=a.findViewById(android.R.id.content);if(!(parent instanceof FrameLayout))return;FrameLayout decor=(FrameLayout)parent;
        if(transientNotice!=null)decor.removeView(transientNotice);
        TextView banner=text(message,13,TEXT,true);banner.setGravity(Gravity.CENTER);banner.setBackground(shape(0xff182b40,0xff101e2e,RADIUS,true));pad(banner,14,12);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);lp.setMargins(dp(20),0,dp(20),dp(16));decor.addView(banner,lp);transientNotice=banner;
        banner.postDelayed(()->{if(banner.getParent()==decor)decor.removeView(banner);if(transientNotice==banner)transientNotice=null;},3200);
    }
    private Dialog panel(String heading,View content,String cancel,String okay,BooleanSupplier accept){
        Dialog dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell=column();shell.setBackground(shape(0xff142334,0xff0b1622,18,true));shell.setPadding(dp(16),dp(17),dp(16),dp(14));
        add(shell,text(heading,18,TEXT,true));gap(shell,12);
        ScrollView sc=new ScrollView(a){@Override protected void onMeasure(int ws,int hs){int limit=(int)(a.getResources().getDisplayMetrics().heightPixels*.58f);int available=MeasureSpec.getMode(hs)==MeasureSpec.UNSPECIFIED?limit:Math.min(limit,MeasureSpec.getSize(hs));super.onMeasure(ws,MeasureSpec.makeMeasureSpec(Math.max(dp(80),available),MeasureSpec.AT_MOST));}};
        sc.setVerticalScrollBarEnabled(false);sc.setClipToPadding(false);sc.addView(content,new ScrollView.LayoutParams(-1,-2));add(shell,sc);
        TextView error=text("",12,0xffffb4aa,true);error.setVisibility(View.GONE);pad(error,0,8);add(shell,error);
        if(cancel!=null||okay!=null){gap(shell,12);LinearLayout actions=row();if(cancel!=null){weight(actions,button(cancel,null,false,dialog::dismiss));}if(cancel!=null&&okay!=null)gap(actions,9);if(okay!=null)weight(actions,button(okay,null,true,()->{if(accept==null||accept.getAsBoolean())dialog.dismiss();}));add(shell,actions);}
        dialog.setContentView(shell);dialog.setCancelable(true);dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(d->{if(activePanel==dialog){activePanel=null;panelNotice=null;}});if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        activePanel=dialog;panelNotice=error;dialog.show();Window window=dialog.getWindow();if(window!=null){
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attr=window.getAttributes();attr.dimAmount=.64f;window.setAttributes(attr);
            window.setLayout(Math.min(a.getResources().getDisplayMetrics().widthPixels-dp(32),dp(390)),-2);window.setGravity(Gravity.CENTER);window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        return dialog;
    }
    private LinearLayout messageView(String message){LinearLayout content=column();add(content,text(message,14,MUTED,false));return content;}
    private void message(String heading,String message){panel(heading,messageView(message),null,"Kapat",null);}
    private void confirm(String name,String message,Runnable yes){
        final Dialog[] holder=new Dialog[1];holder[0]=panel(name,messageView(message),"Vazgeç","Onayla",()->{holder[0].dismiss();yes.run();return true;});
    }
    private void choose(String heading,String[] options,IntConsumer selected){
        LinearLayout list=column();final Dialog[] holder=new Dialog[1];
        for(int i=0;i<options.length;i++){final int index=i;LinearLayout item=row();ripple(item,false,10);pad(item,12,11);item.setMinimumHeight(dp(45));weight(item,text(options[i],14,TEXT,false));item.addView(new Glyph("next",MUTED),new LinearLayout.LayoutParams(dp(17),dp(17)));item.setContentDescription(options[i]);click(item,()->{holder[0].dismiss();selected.accept(index);});add(list,item);if(i<options.length-1)gap(list,7);}
        holder[0]=panel(heading,list,"Vazgeç",null,null);
    }
    private void formDialog(String heading,LinearLayout form,String okay,BooleanSupplier accept){panel(heading,form,"Vazgeç",okay,accept);}
    private boolean saved(){if(data.save())return true;toast("Kayıt yapılamadı. Depolama alanını kontrol edin.");return false;}
    private EditText field(String label,String initial,int type,LinearLayout target){
        add(target,text(label,13,MUTED,true));gap(target,7);
        EditText e=input(initial,label,type);add(target,e);gap(target,12);return e;
    }
    private EditText input(String initial,String hint,int type){
        EditText e=new EditText(a);e.setText(initial);e.setHint(hint);e.setTextSize(14);e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTypeface(Typeface.create(FONT,Typeface.NORMAL));
        e.setInputType(type);e.setSingleLine((type&InputType.TYPE_TEXT_FLAG_MULTI_LINE)==0);e.setBackground(shape(SURFACE_TOP,SURFACE,12,true));pad(e,12,8);e.setMinHeight(dp(42));e.setSelectAllOnFocus(false);return e;
    }
    private String value(EditText e){return e.getText().toString().trim();}
    private static final int TXT=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, NUM=InputType.TYPE_CLASS_NUMBER, DEC=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL, PHONE=InputType.TYPE_CLASS_PHONE, MULTI=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    private void pair(LinearLayout parent,String label,String val,int color,boolean bold){
        LinearLayout r=row();TextView l=text(label,14,TEXT,bold);weight(r,l);TextView t=text(val,14,color,bold);t.setGravity(Gravity.END);r.addView(t);add(parent,r);gap(parent,9);
    }
    private View badge(String s,int color){TextView t=text(s,12,color,true);t.setBackground(shape(color==GREEN?0xff00884c:color==GOLD?0xff5b4320:0xff602638,color==GREEN?0xff006c3e:color==GOLD?0xff493518:0xff48202b,20,false));t.setTextColor(color==GREEN?WHITE:color);pad(t,14,6);return t;}
    private void home(){
        begin("home",null);body.setPadding(0,0,0,dp(16));
        FrameLayout hero=new FrameLayout(a);body.addView(hero,new LinearLayout.LayoutParams(-1,dp(154)));hero.addView(new HeroWaves(),new FrameLayout.LayoutParams(-1,-1));
        LinearLayout logo=column();logo.setGravity(Gravity.CENTER);ImageView mark=new ImageView(a);mark.setImageDrawable(mark(WHITE));mark.setScaleType(ImageView.ScaleType.FIT_CENTER);logo.addView(mark,new LinearLayout.LayoutParams(dp(110),dp(60)));gap(logo,1);
        TextView brand=text("ANKA",31,WHITE,true);brand.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));brand.setLetterSpacing(.045f);brand.setGravity(Gravity.CENTER);add(logo,brand);gap(logo,3);
        TextView subtitle=text("GÜVENLİK SİSTEMLERİ",12,WHITE,true);subtitle.setLetterSpacing(.025f);subtitle.setGravity(Gravity.CENTER);add(logo,subtitle);logo.setContentDescription("ANKA Güvenlik Sistemleri");
        FrameLayout.LayoutParams logoParams=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);logoParams.topMargin=dp(10);hero.addView(logo,logoParams);
        FrameLayout.LayoutParams menu=new FrameLayout.LayoutParams(dp(46),dp(46),Gravity.START|Gravity.TOP);menu.leftMargin=dp(10);menu.topMargin=dp(6);hero.addView(square("menu","Ayarlar",this::settings),menu);
        FrameLayout.LayoutParams bell=new FrameLayout.LayoutParams(dp(46),dp(46),Gravity.END|Gravity.TOP);bell.rightMargin=dp(10);bell.topMargin=dp(6);hero.addView(square("bell","Bekleyen teklifler",()->{quoteFilter="Bekliyor";quotes();}),bell);
        LinearLayout content=column();pad(content,14,9);add(body,content);
        int approved=0,pending=0;long revenue=0;
        for(Quote q:data.quotes){if("Onaylandı".equals(q.status)){approved++;revenue+=Money.net(q.subtotal(),q.discount);}else if("Bekliyor".equals(q.status))pending++;}
        LinearLayout r=row();homeCell(r,homeStat("file","Toplam Teklif",String.valueOf(data.quotes.size()),BLUE),62);gap(r,10);homeCell(r,homeStat("check","Onaylanan",String.valueOf(approved),GREEN),62);add(content,r);gap(content,10);
        r=row();homeCell(r,homeStat("clock","Bekleyen",String.valueOf(pending),PURPLE),62);gap(r,10);homeCell(r,homeStat("coins","Toplam Ciro",Money.format(revenue).replace(",00",""),GOLD),62);add(content,r);gap(content,12);
        View create=button("Yeni Teklif Oluştur","plus",true,()->newQuote(null));content.addView(create,new LinearLayout.LayoutParams(-1,dp(46)));gap(content,12);
        r=row();homeCell(r,homeTile("box","Ürünler",this::products),64);gap(r,10);homeCell(r,homeTile("users","Müşteriler",this::customers),64);add(content,r);gap(content,10);
        r=row();homeCell(r,homeTile("file","Teklifler",()->{quoteFilter="Tümü";quotes();}),64);gap(r,10);homeCell(r,homeTile("chart","Raporlar",this::reports),64);add(content,r);
    }
    private void homeCell(LinearLayout r,View child,int height){r.addView(child,new LinearLayout.LayoutParams(0,dp(height),1));}
    private View homeStat(String icon,String caption,String value,int color){
        LinearLayout b=row();card(b);pad(b,11,7);
        b.addView(new Glyph(icon,color),new LinearLayout.LayoutParams(dp(29),dp(29)));gap(b,9);
        LinearLayout c=column();TextView label=text(caption,12,TEXT,false);label.setSingleLine(true);add(c,label);gap(c,4);TextView v=text(value,18,TEXT,true);v.setSingleLine(true);v.setAutoSizeTextTypeUniformWithConfiguration(11,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);add(c,v);weight(b,c);return b;
    }
    private View homeTile(String icon,String label,Runnable action){
        LinearLayout b=column();b.setGravity(Gravity.CENTER);ripple(b,false,RADIUS);pad(b,6,5);
        b.addView(new Glyph(icon,0xff469cff),new LinearLayout.LayoutParams(dp(26),dp(26)));gap(b,5);TextView t=text(label,13,TEXT,true);t.setGravity(Gravity.CENTER);add(b,t);b.setContentDescription(label);click(b,action);return b;
    }
    private View stat(String icon,String caption,String value,int color){
        LinearLayout b=column();b.setMinimumHeight(dp(70));b.setGravity(Gravity.CENTER_VERTICAL);b.setBackground(shape(color==GREEN?0xff073d2b:0xff302053,color==GREEN?0xff063123:0xff24173e,RADIUS,true));pad(b,11,8);
        LinearLayout top=row();top.addView(new Glyph(icon,color),new LinearLayout.LayoutParams(dp(22),dp(22)));gap(top,7);top.addView(text(caption,13,color,true));add(b,top);gap(b,5);add(b,text(value,18,WHITE,true));return b;
    }
    private View tile(String icon,String label,Runnable action){
        LinearLayout b=column();b.setGravity(Gravity.CENTER);ripple(b,false,RADIUS);pad(b,6,8);b.setMinimumHeight(dp(60));
        b.addView(new Glyph(icon,0xff469cff),new LinearLayout.LayoutParams(dp(24),dp(24)));gap(b,4);TextView t=text(label,13,TEXT,true);t.setGravity(Gravity.CENTER);add(b,t);b.setContentDescription(label);click(b,action);return b;
    }
    private void chips(LinearLayout target,String[] options,String active,java.util.function.Consumer<String> on){
        HorizontalScrollView s=new HorizontalScrollView(a);s.setHorizontalScrollBarEnabled(false);
        LinearLayout r=row();for(String option:options){TextView t=text("Disk".equals(option)?"Disk / HDD":option,12,TEXT,true);pad(t,13,8);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(36));ripple(t,option.equals(active),13);click(t,()->on.accept(option));r.addView(t);gap(r,7);}s.addView(r);add(target,s);gap(target,12);
    }
    private String[] cats(){String[] all=new String[CATEGORIES.length+1];all[0]="Tümü";System.arraycopy(CATEGORIES,0,all,1,CATEGORIES.length);return all;}
    private void search(LinearLayout target,String hint,java.util.function.Consumer<String> change){
        EditText e=input("",hint,InputType.TYPE_CLASS_TEXT);e.setCompoundDrawablesWithIntrinsicBounds(new GlyphDrawable("search"),null,null,null);e.setCompoundDrawablePadding(dp(10));
        e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int af){}public void onTextChanged(CharSequence s,int st,int before,int c){change.accept(s.toString());}public void afterTextChanged(Editable ed){}});
        add(target,e);gap(target,12);
    }
    private boolean categoryMatches(String category,String filter){
        if("Tümü".equals(filter)||filter.equals(category))return true;
        return "Aksesuar".equals(filter)&&"Aksesuar".equals(category);
    }
    private boolean cameraSubcategoryMatches(Catalog.Item item,boolean inWizard){String filter=inWizard?wizardCameraSubcategory:cameraSubcategory;return "Tümü".equals(filter)||item.subCategory.contains("|"+filter+"|")||filter.equals(item.subCategory);}
    private boolean matches(String text,String query){return text.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT));}
    // No sample product creation. Catalog is downloaded only on first use or explicit refresh.
    private void requestCatalog(boolean force){
        if(catalogBusy||(!force&&catalogAttempted))return;
        catalogAttempted=true;catalogBusy=true;catalogError="";
        if(catalogRedraw!=null)catalogRedraw.run();
        new Thread(()->{
            Catalog.Snapshot result=null;String error="";
            if(!force)try{result=remoteCatalog.load();}catch(Exception ignored){}
            if(result==null)try{result=remoteCatalog.refresh();}catch(Exception ex){error="Katalog indirilemedi. İnternet bağlantısını kontrol edip yeniden deneyin.";}
            final Catalog.Snapshot completed=result;final String failure=error;
            a.runOnUiThread(()->{
                if(a.isDestroyed()||a.isFinishing())return;
                catalogBusy=false;catalogError=failure;if(completed!=null)catalogSnapshot=completed;
                if(catalogRedraw!=null)catalogRedraw.run();
                else if("settings".equals(screen))toast(completed!=null?"Katalog güncellendi. "+completed.items.size()+" ürün.":failure);
            });
        },"anka-catalog-download").start();
    }
    private void connectCatalogList(LinearLayout list,boolean inWizard){
        String selectedCategory=inWizard?wizardCategory:productCategory;
        if("İşçilik".equals(selectedCategory)){add(body,list);showLaborPrice(list,inWizard);return;}
        final String[] query={""};
        if((!inWizard&&productSearchOpen)||inWizard)search(body,"Marka, model veya ürün ara...",q->{query[0]=q;catalogLimit=CATALOG_PAGE;if(catalogRedraw!=null)catalogRedraw.run();});
        if(inWizard)chips(body,cats(),wizardCategory,c->{wizardCategory=c;wizardCameraSubcategory="Tümü";wizard();});
        if((inWizard?wizardCategory:productCategory).equals("Kamera"))chips(body,new String[]{"Tümü","IP kamera","AHD kamera","HD-TVI kamera","HD-CVI kamera","Analog kamera","Wi-Fi kamera"},inWizard?wizardCameraSubcategory:cameraSubcategory,c->{if(inWizard)wizardCameraSubcategory=c;else cameraSubcategory=c;catalogLimit=CATALOG_PAGE;if(catalogRedraw!=null)catalogRedraw.run();});
        add(body,list);
        catalogRedraw=()->{if(inWizard)renderWizardProducts(list,query[0]);else renderProducts(list,query[0]);};
        catalogRedraw.run();requestCatalog(false);
    }
    private void showLaborPrice(LinearLayout list,boolean inWizard){
        list.removeAllViews();
        EditText price=field("İşçilik fiyatı (₺)","",DEC,list);
        add(list,button(inWizard?"Teklife Ekle":"Kaydet","check",true,()->{
            try{
                long amount=Money.parse(value(price));
                if(amount<=0)throw new IllegalArgumentException();
                Product labor=null;
                for(Product p:data.products)if("İşçilik".equals(p.category)){labor=p;break;}
                if(labor==null){labor=new Product();labor.id="labor:default";labor.name="İşçilik";labor.category="İşçilik";data.products.add(labor);}
                long old=labor.price;labor.price=amount;labor.cost=0;
                if(inWizard){
                    Line line=draftLine(labor.id);
                    if(line==null){line=Line.from(labor);line.qty=1;draft.lines.add(line);}else line.price=amount;
                    refreshWizardAmount();wizard();
                }else if(saved())products();
                else labor.price=old;
            }catch(RuntimeException ex){toast("İşçilik fiyatını kontrol edin.");}
        }));
    }
    private Product catalogProduct(Catalog.Item item){
        for(Product p:data.products)if(item.key().equals(p.catalogKey))return p;return null;
    }
    private void appendCatalog(LinearLayout list,String query,String category,boolean inWizard){
        if(catalogSnapshot==null){
            add(list,empty(catalogBusy?"Gerçek ürün kataloğu yükleniyor…":catalogError.isEmpty()?"Hazır katalog yükleniyor.":catalogError,catalogBusy?null:"Kataloğu indir",catalogBusy?null:()->requestCatalog(true)));return;
        }
        if(catalogBusy||!catalogError.isEmpty())add(list,text(catalogBusy?"Katalog güncelleniyor…":catalogError+" Eski katalog korunuyor.",12,MUTED,false));
        HashSet<String> owned=new HashSet<>();for(Product p:data.products)if(!p.catalogKey.isEmpty())owned.add(p.catalogKey);
        if(inWizard)for(Line line:draft.lines)if(line.productId.startsWith("catalog:"))owned.add(line.productId.substring(8));
        String q=query.trim().toLowerCase(Locale.ROOT);int matching=0,shown=0;
        for(Catalog.Item item:catalogSnapshot.items){
            if(owned.contains(item.key())||!categoryMatches(item.category,category)||("Kamera".equals(category)&&!cameraSubcategoryMatches(item,inWizard))||!item.search().contains(q))continue;
            matching++;if(shown>=catalogLimit)continue;shown++;
            LinearLayout b=row();card(b);pad(b,8,8);
            b.setMinimumHeight(dp(inWizard?70:76));b.addView(productArtwork(item,inWizard),new LinearLayout.LayoutParams(dp(inWizard?56:60),dp(inWizard?54:60)));gap(b,8);
            LinearLayout c=column();add(c,text(item.name(),14,TEXT,true));if(!item.spec.isEmpty()){gap(c,4);add(c,text(item.spec,12,MUTED,false));}
            gap(c,4);add(c,text("Fiyat belirle",12,BLUE,true));weight(b,c);
            b.addView(square("next","Fiyat belirle: "+item.name(),()->catalogPrice(item,inWizard)),new LinearLayout.LayoutParams(dp(40),dp(42)));
            click(b,()->catalogPrice(item,inWizard));add(list,b);gap(list,10);
        }
        if(matching>shown){add(list,button("Daha Fazla ("+shown+"/"+matching+")","next",false,()->{catalogLimit+=CATALOG_PAGE;if(catalogRedraw!=null)catalogRedraw.run();}));gap(list,10);}
        if(list.getChildCount()==0)add(list,empty("Bu filtrede ürün bulunamadı.",null,null));
        add(list,text(String.valueOf(catalogSnapshot.items.size())+" model • Kamera kataloğu: CCTV Camera Database (CC0). Aksesuarlar: ürün kaynakları. Görseller temsili; fiyat ve stok bilgisi yok.",11,MUTED,false));gap(list,10);
    }
    private void openCatalogSource(String url){
        try{if(!url.startsWith("https://"))return;a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(RuntimeException ex){toast("Bağlantı açılamadı.");}
    }
    private void catalogPrice(Catalog.Item item,boolean inWizard){
        Product existing=catalogProduct(item);
        LinearLayout form=column();if(!item.spec.isEmpty()){add(form,text(item.spec,13,MUTED,false));gap(form,10);}
        if(!item.source.isEmpty()){add(form,button("Ürün kaynağı","file",false,()->openCatalogSource(item.source)));gap(form,10);}
        add(form,text("Fiyatlar TL cinsinden sizin tarafınızdan belirlenir.",12,MUTED,false));gap(form,8);
        EditText cost=field("Alış fiyatı (₺)",existing==null?"":Money.input(existing.cost),DEC,form);
        EditText price=field("Satış fiyatı (₺)",existing==null?"":Money.input(existing.price),DEC,form);
        formDialog(item.name(),form,inWizard?"Teklife Ekle":"Kaydet",()->{
            try{
                long c=Money.parse(value(cost)),p=Money.parse(value(price));
                if(p<=0)throw new IllegalArgumentException("Satış fiyatı sıfırdan büyük olmalı.");
                Product product=existing==null?new Product():existing;
                long oldCost=product.cost,oldPrice=product.price;
                if(existing==null){product.id="catalog:"+item.key();product.catalogKey=item.key();product.name=item.name();product.category=item.category;product.catalogSpec=item.spec;product.catalogSource=item.source;data.products.add(product);}
                product.cost=c;product.price=p;
                if(!saved()){if(existing==null)data.products.remove(product);else{product.cost=oldCost;product.price=oldPrice;}return false;}
                if(inWizard){Line l=draftLine(product.id);if(l==null)draft.lines.add(Line.from(product));else l.qty=Math.min(Money.MAX_QTY,l.qty+1);refreshWizardAmount();}
                if(catalogRedraw!=null)catalogRedraw.run();return true;
            }catch(RuntimeException ex){toast(ex.getMessage()==null?"Fiyatları kontrol edin.":ex.getMessage());return false;}
        });
    }
    private void products(){
        begin("products","Ürünler");
        headerAction("search","Ürün ara",()->{productSearchOpen=!productSearchOpen;products();});
        headerAction("box","Kataloğu güncelle",()->requestCatalog(true));
        chips(body,cats(),productCategory,(c)->{productCategory=c;products();});
        LinearLayout list=column();connectCatalogList(list,false);
        floatingAdd("Yeni Ürün",()->productEdit(null));
    }
    private void renderProducts(LinearLayout list,String q){
        list.removeAllViews();for(Product p:data.products){
            if(!categoryMatches(p.category,productCategory)||("Kamera".equals(productCategory)&&!"Tümü".equals(cameraSubcategory))||!matches(p.name+" "+p.category+" "+p.catalogSpec,q))continue;
            LinearLayout b=row();card(b);pad(b,8,8);b.setMinimumHeight(dp(76));b.addView(productArtwork(p.category,false),new LinearLayout.LayoutParams(dp(60),dp(60)));gap(b,10);
            LinearLayout c=column();add(c,text(p.name,14,TEXT,true));gap(c,4);TextView price=text("Alış: "+Money.format(p.cost)+"    Satış: "+Money.format(p.price),12,TEXT,false);add(c,price);gap(c,3);add(c,text("Kâr: "+Money.markup(p.cost,p.price),12,GREEN,true));if(!p.catalogSpec.isEmpty())add(c,text(p.catalogSpec,11,MUTED,false));weight(b,c);
            b.addView(square("more","Ürün işlemleri",()->productMenu(p)),new LinearLayout.LayoutParams(dp(24),dp(42)));click(b,()->productEdit(p));add(list,b);gap(list,10);
        }
        appendCatalog(list,q,productCategory,false);
    }
    private View productArtwork(String category,boolean wizard){
        String key="Kamera".equals(category)?"camera":"Kayıt Cihazı".equals(category)?"xvr":"Disk".equals(category)?"disk":("Aksesuar".equals(category)||"Kablo".equals(category))?"cable":null;
        if("BNC / Konnektör".equals(category))return new Glyph("connector",BLUE);
        if("PoE Switch".equals(category))return new Glyph("networkSwitch",BLUE);
        if("Adaptör".equals(category))return new Glyph("powerAdapter",BLUE);
        if("Montaj".equals(category))return new Glyph("mount",BLUE);
        if(key==null)return new Glyph("edit",BLUE);
        String asset=(wizard&&!"cable".equals(key)?"wizard_":"product_")+key;
        return artwork(asset);
    }
    private View productArtwork(Catalog.Item item,boolean wizard){
        String m=item.model.toUpperCase(Locale.ROOT);
        if("Power Jak".equals(item.category))return new Glyph(m.contains("ERKEK")?"powerMale":m.contains("DISI")?"powerFemale":m.contains("COKL")?"powerSplitter":"powerAdapter",BLUE);
        if("BNC / Konnektör".equals(item.category))return new Glyph(m.contains("VIDALI")?"bncScrew":m.contains("YAYLI")?"bncSpring":m.contains("SIKMALI")?"bncCrimp":m.contains("LEHIMLI")?"bncSolder":m.contains("DISI")?"bncFemale":m.contains("BIRLESTIRICI")?"bncJoin":m.startsWith("RJ45")?"rj45":m.contains("BALUN")?"videoBalun":"connector",BLUE);
        if("Kablo".equals(item.category))return new Glyph((m.contains("RG")||item.spec.toUpperCase(Locale.ROOT).contains("75 Ω"))?"coaxCable":"ethernetCable",BLUE);
        if("PoE Switch".equals(item.category))return new Glyph("networkSwitch",BLUE);
        if("Adaptör".equals(item.category))return new Glyph("powerAdapter",BLUE);
        if("Aksesuar".equals(item.category))return new Glyph(m.startsWith("KARE")?"boxSquare":m.startsWith("YUVARLAK")?"boxRound":m.startsWith("SU-GECIRMEZ")?"boxWater":m.startsWith("DIREK")?"mountPole":m.startsWith("KOS")?"mountCorner":m.contains("KAMERA")?"cameraBracket":"mount",BLUE);
        return productArtwork(item.category,wizard);
    }
    private void productMenu(Product p){choose(p.name,new String[]{"Düzenle","Sil"},i->{if(i==0)productEdit(p);else confirm("Ürün silinsin mi?","Önceden kaydedilmiş teklifler değişmez.",()->{data.products.remove(p);if(saved())products();});});}
    private void productEdit(Product p){
        begin("productEdit",p==null?"Yeni Ürün":"Ürün Düzenle");
        if(p!=null&&!p.catalogSpec.isEmpty()){add(body,text(p.catalogSpec,13,MUTED,false));gap(body,10);}
        if(p!=null&&!p.catalogSource.isEmpty()){add(body,button("Ürün kaynağı","file",false,()->openCatalogSource(p.catalogSource)));gap(body,10);}
        EditText name=field("Ürün adı",p==null?"":p.name,TXT,body);
        add(body,text("Kategori",13,MUTED,true));gap(body,7);String[] category={p==null?CATEGORIES[0]:p.category};LinearLayout selection=row();selection.setBackground(shape(SURFACE_TOP,SURFACE,10,true));pad(selection,12,9);selection.setMinimumHeight(dp(44));TextView categoryLabel=text(category[0],14,TEXT,false);weight(selection,categoryLabel);selection.addView(new Glyph("chevron",MUTED),new LinearLayout.LayoutParams(dp(20),dp(20)));selection.setContentDescription("Kategori seç");click(selection,()->choose("Kategori",CATEGORIES,i->{category[0]=CATEGORIES[i];categoryLabel.setText(category[0]);}));add(body,selection);gap(body,12);
        EditText cost=field("Alış fiyatı (₺)",p==null?"0":Money.input(p.cost),DEC,body);
        EditText price=field("Satış fiyatı (₺)",p==null?"":Money.input(p.price),DEC,body);
        footer(button("Kaydet","check",true,()->{
            try{String n=value(name);if(n.isEmpty())throw new IllegalArgumentException("Ürün adı gerekli.");long c=Money.parse(value(cost)),s=Money.parse(value(price));Product x=p==null?new Product():p;x.name=n;x.category=category[0];x.cost=c;x.price=s;if(p==null)data.products.add(x);hideKeyboard();if(saved())products();}catch(RuntimeException ex){toast(ex.getMessage()==null?"Fiyatları kontrol edin.":ex.getMessage());}
        }));
    }
    private void customers(){
        begin("customers","Müşteriler");LinearLayout list=column();search(body,"Müşteri ara...",q->renderCustomers(list,q));add(body,list);renderCustomers(list,"");
        footer(button("Yeni Müşteri","plus",true,()->customerEdit(null)));
    }
    private void renderCustomers(LinearLayout list,String query){
        list.removeAllViews();for(Customer c:data.customers){if(!matches(c.name+" "+c.phone,query))continue;
            LinearLayout b=row();card(b);b.addView(new Glyph("user",BLUE),new LinearLayout.LayoutParams(dp(38),dp(38)));gap(b,12);LinearLayout x=column();add(x,text(c.name,16,TEXT,true));gap(x,6);add(x,text(c.phone.isEmpty()?"Telefon eklenmedi":c.phone,13,MUTED,false));weight(b,x);b.addView(square("more","Müşteri işlemleri",()->choose(c.name,new String[]{"Düzenle","Sil"},i->{if(i==0)customerEdit(c);else confirm("Müşteri silinsin mi?","Eski teklifler korunur.",()->{data.customers.remove(c);if(saved())customers();});})),new LinearLayout.LayoutParams(dp(40),dp(40)));click(b,()->customerEdit(c));add(list,b);gap(list,10);}
        if(list.getChildCount()==0)add(list,empty(data.customers.isEmpty()?"Henüz müşteri eklenmedi.":"Müşteri bulunamadı.",null,null));
    }
    private void customerEdit(Customer c){
        begin("customerEdit",c==null?"Yeni Müşteri":"Müşteri Düzenle");EditText name=field("Ad / Firma",c==null?"":c.name,TXT,body),phone=field("Telefon",c==null?"":c.phone,PHONE,body),address=field("Adres",c==null?"":c.address,MULTI,body);
        footer(button("Kaydet","check",true,()->{if(value(name).isEmpty()){toast("Müşteri adı gerekli.");return;}Customer x=c==null?new Customer():c;x.name=value(name);x.phone=value(phone);x.address=value(address);if(c==null)data.customers.add(x);hideKeyboard();if(saved())customers();}));
    }
    private void newQuote(Quote original){editing=original!=null;selected=original;draft=original==null?new Quote():original.copy();step=0;wizardCategory="Tümü";wizard();}
    private void wizard(){
        begin("wizard",editing?"Teklif Düzenle":"Yeni Teklif");steps();gap(body,10);
        switch(step){case 0:wizardCustomer();break;case 1:wizardProducts();break;case 2:wizardDetail();break;default:wizardSummary();}
    }
    private void steps(){
        View v=new View(a){
            @Override protected void onMeasure(int widthSpec,int heightSpec){int width=View.MeasureSpec.getSize(widthSpec);float unit=Math.min(width/342f,dp(1.15f));setMeasuredDimension(width,Math.max(dp(66),Math.round(70*unit)));}
            @Override protected void onDraw(Canvas c){float w=getWidth(),unit=Math.min(w/342f,dp(1.15f));float cy=19*unit;Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStrokeWidth(2*unit);String[] names={"Müşteri","Ürünler","Detay","Özet"};
                for(int i=0;i<3;i++){float x=w*(i+.5f)/4f;float next=w*(i+1.5f)/4f;p.setColor(i<step?0xff174f89:BORDER);c.drawLine(x+17*unit,cy,next-17*unit,cy,p);}
                for(int i=0;i<4;i++){float x=w*(i+.5f)/4f,r=16.5f*unit;p.setShader(new LinearGradient(x,cy-r,x,cy+r,i==step?BLUE:0xff385068,i==step?BLUE_DARK:0xff203143,Shader.TileMode.CLAMP));c.drawCircle(x,cy,r,p);p.setShader(null);pdfText(c,String.valueOf(i+1),x,cy+5*unit,16*unit,WHITE,true,Paint.Align.CENTER);pdfText(c,names[i],x,cy+38*unit,15*unit,i==step?TEXT:MUTED,i==step,Paint.Align.CENTER);}
            }
        };v.setContentDescription("Adım "+(step+1)+"/4: "+new String[]{"Müşteri","Ürünler","Detay","Özet"}[step]);body.addView(v,new LinearLayout.LayoutParams(-1,-2));line(body);
    }
    private void wizardCustomer(){
        if(!data.customers.isEmpty()){add(body,button("Kayıtlı Müşteri Seç","users",false,()->{String[] names=new String[data.customers.size()];for(int i=0;i<names.length;i++)names[i]=data.customers.get(i).name;choose("Müşteri Seç",names,i->{Customer c=data.customers.get(i);wizardName.setText(c.name);wizardPhone.setText(c.phone);wizardAddress.setText(c.address);});}));gap(body,14);}
        wizardName=field("Müşteri / Firma",draft.customer,TXT,body);wizardPhone=field("Telefon",draft.phone,PHONE,body);wizardAddress=field("Adres",draft.address,MULTI,body);
        footer(button("Devam Et","next",true,this::advance));
    }
    private void wizardProducts(){
        LinearLayout list=column();connectCatalogList(list,true);
        LinearLayout foot=row();foot.setBackground(shape(0xff0c2135,0xff071827,15,true));pad(foot,14,9);LinearLayout total=column();add(total,text("Ara Toplam:",14,TEXT,true));gap(total,2);TextView amount=text(Money.format(draft.subtotal()),19,TEXT,true);add(total,amount);weight(foot,total);gap(foot,8);foot.addView(button("Devam Et","next",true,this::advance),new LinearLayout.LayoutParams(dp(143),dp(46)));footer(foot);wizardAmount=amount;
    }
    private TextView wizardAmount;
    private Line draftLine(String id){for(Line l:draft.lines)if(l.productId.equals(id))return l;return null;}
    private void renderWizardProducts(LinearLayout list,String query){
        list.removeAllViews();
        // Existing quote snapshots stay selectable even if catalog items were deleted.
        List<Product> catalog=new ArrayList<>(data.products);
        for(Line snap:draft.lines){boolean found=false;for(Product p:catalog)if(p.id.equals(snap.productId)){found=true;break;}if(!found){Product p=new Product();p.id=snap.productId;p.name=snap.name;p.category=snap.category;p.price=snap.price;p.cost=snap.cost;catalog.add(p);}}
        for(Product p:catalog){if(!categoryMatches(p.category,wizardCategory)||("Kamera".equals(wizardCategory)&&!"Tümü".equals(wizardCameraSubcategory))||!matches(p.name+" "+p.catalogSpec,query))continue;
            LinearLayout b=row();card(b);pad(b,8,8);b.setMinimumHeight(dp(70));b.addView(productArtwork(p.category,true),new LinearLayout.LayoutParams(dp(56),dp(54)));gap(b,8);
            LinearLayout c=column();Line existing=draftLine(p.id);add(c,text(existing==null?p.name:existing.name,13,TEXT,true));gap(c,4);add(c,text(Money.format(existing==null?p.price:existing.price),14,TEXT,true));weight(b,c);gap(b,5);
            LinearLayout qty=row();TextView count=text(String.valueOf(existing==null?0:existing.qty),16,TEXT,true);count.setGravity(Gravity.CENTER);
            View minus=quantityButton("−",false,()->changeQty(p,-1,count));View plus=quantityButton("+",true,()->changeQty(p,1,count));qty.addView(minus,new LinearLayout.LayoutParams(dp(32),dp(36)));qty.addView(count,new LinearLayout.LayoutParams(dp(30),-2));qty.addView(plus,new LinearLayout.LayoutParams(dp(32),dp(36)));b.addView(qty);add(list,b);gap(list,10);
        }
        appendCatalog(list,query,wizardCategory,true);
        gap(list,4);add(list,button("Özel Ürün / Hizmet Ekle","plus",false,()->customLine(list)));
    }
    private void customLine(LinearLayout list){
        LinearLayout form=column();EditText n=field("Ürün / Hizmet","",TXT,form),p=field("Birim fiyat (₺)","",DEC,form),c=field("Maliyet (₺)","0",DEC,form);
        formDialog("Özel Kalem",form,"Ekle",()->{try{if(value(n).isEmpty())throw new IllegalArgumentException("Ad gerekli.");Product product=new Product();product.name=value(n);product.category="İşçilik";product.price=Money.parse(value(p));product.cost=Money.parse(value(c));draft.lines.add(Line.from(product));if(catalogRedraw!=null)catalogRedraw.run();refreshWizardAmount();return true;}catch(RuntimeException ex){toast("Ad ve fiyatları kontrol edin.");return false;}});
    }
    private View quantityButton(String label,boolean primary,Runnable action){TextView b=text(label,21,WHITE,true);b.setGravity(Gravity.CENTER);if(primary)ripple(b,true,8);else b.setBackground(shape(0xff2d4a67,0xff223b55,8,false));b.setContentDescription(primary?"Adedi artır":"Adedi azalt");click(b,action);return b;}
    private void changeQty(Product p,int delta,TextView count){
        Line l=draftLine(p.id);if(l==null&&delta>0){l=Line.from(p);draft.lines.add(l);}else if(l!=null){l.qty=Math.max(0,Math.min(Money.MAX_QTY,l.qty+delta));if(l.qty==0)draft.lines.remove(l);}
        l=draftLine(p.id);count.setText(String.valueOf(l==null?0:l.qty));refreshWizardAmount();
    }
    private void refreshWizardAmount(){if(wizardAmount!=null)wizardAmount.setText(Money.format(draft.subtotal()));}
    private void wizardDetail(){
        wizardDiscount=field("İndirim (₺)",Money.input(draft.discount),DEC,body);wizardVat=field("KDV oranı (%)",String.valueOf(draft.vat),NUM,body);wizardValidity=field("Geçerlilik (gün)",String.valueOf(draft.validity),NUM,body);wizardNotes=field("Not / Açıklama",draft.notes,MULTI,body);
        section("Seçilen kalemler");for(Line l:draft.lines){LinearLayout b=column();card(b);pair(b,l.name+" × "+l.qty,Money.format(l.amount()),TEXT,true);add(b,button("Birim fiyatı / adedi düzenle","edit",false,()->editLine(l)));add(body,b);gap(body,10);}
        footer(button("Devam Et","next",true,this::advance));
    }
    private void editLine(Line l){
        if(!collectStep(true))return;LinearLayout form=column();EditText qty=field("Adet",String.valueOf(l.qty),NUM,form),price=field("Birim fiyat",Money.input(l.price),DEC,form);
        formDialog(l.name,form,"Kaydet",()->{try{int amount=Integer.parseInt(value(qty));if(amount<1||amount>Money.MAX_QTY)throw new IllegalArgumentException();long p=Money.parse(value(price));l.qty=amount;l.price=p;wizard();return true;}catch(RuntimeException ex){toast("Adet veya fiyat geçersiz.");return false;}});
    }
    private boolean collectStep(boolean validate){
        if(step==0){draft.customer=value(wizardName);draft.phone=value(wizardPhone);draft.address=value(wizardAddress);if(validate&&draft.customer.isEmpty()){toast("Müşteri adı gerekli.");return false;}}
        else if(step==1&&validate&&draft.lines.isEmpty()){toast("En az bir ürün veya hizmet ekleyin.");return false;}
        else if(step==2){draft.notes=value(wizardNotes);try{long discount=Money.parse(value(wizardDiscount));int vat=Integer.parseInt(value(wizardVat)),days=Integer.parseInt(value(wizardValidity));if(discount>draft.subtotal()||vat<0||vat>100||days<1||days>3650)throw new IllegalArgumentException();draft.discount=discount;draft.vat=vat;draft.validity=days;}catch(RuntimeException ex){if(validate){toast("İndirim, KDV veya geçerlilik değerlerini kontrol edin.");return false;}}}return true;
    }
    private void advance(){if(!collectStep(true))return;hideKeyboard();step++;wizard();}
    private void wizardSummary(){
        quoteInfo(draft,false);footer(button("Teklifi Kaydet","check",true,()->{
            if(draft.lines.isEmpty()||draft.customer.trim().isEmpty()){toast("Eksik teklif bilgileri.");return;}
            if(draft.number.isEmpty()){draft.number=String.format(Locale.ROOT,"TKL-%04d",data.nextNumber++);data.quotes.add(0,draft);}
            else{for(int i=0;i<data.quotes.size();i++)if(data.quotes.get(i).id.equals(draft.id)){data.quotes.set(i,draft);break;}}
            if(saved()){selected=draft;detail(selected);}
        }));
    }
    private void quotes(){
        begin("quotes","Teklifler");chips(body,new String[]{"Tümü","Bekliyor","Onaylandı","Reddedildi"},quoteFilter,x->{quoteFilter=x;quotes();});LinearLayout list=column();search(body,"Teklif veya müşteri ara...",q->renderQuotes(list,q));add(body,list);renderQuotes(list,"");footer(button("Yeni Teklif","plus",true,()->newQuote(null)));
    }
    private void renderQuotes(LinearLayout list,String query){
        list.removeAllViews();for(Quote q:data.quotes){if(!("Tümü".equals(quoteFilter)||q.status.equals(quoteFilter))||!matches(q.customer+" "+q.number,query))continue;LinearLayout b=column();card(b);LinearLayout r=row();weight(r,text(q.number,18,TEXT,true));r.addView(badge(q.status,statusColor(q.status)));add(b,r);gap(b,10);pair(b,q.customer,Money.format(q.total()),TEXT,true);add(b,text(date(q.created),12,MUTED,false));click(b,()->detail(q));add(list,b);gap(list,10);}
        if(list.getChildCount()==0)add(list,empty("Henüz bu filtrede teklif yok.",null,null));
    }
    private int statusColor(String state){return "Onaylandı".equals(state)?GREEN:"Reddedildi".equals(state)?0xffff8990:GOLD;}
    private String date(long time){return new SimpleDateFormat("dd.MM.yyyy",Money.TR).format(new Date(time));}
    private void detail(Quote q){
        selected=q;begin("detail","Teklif Detayı");
        headerAction("more","Teklif işlemleri",()->choose(q.number,new String[]{"Teklif bilgileri","Tahmini kâr (özel)","Teklifi sil"},i->{if(i==0)message("Teklif Bilgileri","Geçerlilik: "+q.validity+" gün"+(q.address.isEmpty()?"":"\nAdres: "+q.address)+(q.notes.isEmpty()?"":"\nNot: "+q.notes));else if(i==1)message("Tahmini Kâr",Money.format(q.profit()));else confirm("Teklif silinsin mi?","Bu işlem geri alınamaz.",()->{data.quotes.remove(q);if(saved())quotes();});}));
        LinearLayout b=row();card(b);b.setMinimumHeight(dp(48));weight(b,text(q.number,21,TEXT,true));View status=badge(q.status,statusColor(q.status));click(status,()->choose("Teklif Durumu",new String[]{"Bekliyor","Onaylandı","Reddedildi"},i->{q.status=new String[]{"Bekliyor","Onaylandı","Reddedildi"}[i];if(saved())detail(q);}));b.addView(status);add(body,b);gap(body,12);
        quoteInfo(q,true);gap(body,12);LinearLayout r=row();weight(r,tile("file","PDF",()->pdf(q)));gap(r,12);weight(r,tile("share","Paylaş",()->share(q)));gap(r,12);weight(r,tile("edit","Düzenle",()->newQuote(q)));add(body,r);
    }
    private void tablePair(LinearLayout target,String label,String value,boolean bold,int valueColor,int height){
        LinearLayout r=row();pad(r,11,4);r.setMinimumHeight(dp(height));TextView l=text(label,12,TEXT,bold);weight(r,l);gap(r,7);TextView amount=text(value,12,valueColor,bold);amount.setGravity(Gravity.END);r.addView(amount);add(target,r);
    }
    private void quoteInfo(Quote q,boolean detailView){
        LinearLayout customer=row();pad(customer,12,2);customer.setMinimumHeight(dp(49));LinearLayout avatar=row();avatar.setGravity(Gravity.CENTER);avatar.setBackground(shape(0xff0b263b,0xff081c2e,30,false));avatar.addView(new Glyph("user",0xff40aaf8),new LinearLayout.LayoutParams(dp(25),dp(25)));customer.addView(avatar,new LinearLayout.LayoutParams(dp(36),dp(36)));gap(customer,12);
        LinearLayout info=column();add(info,text(q.customer,15,TEXT,true));gap(info,4);if(!q.phone.isEmpty())add(info,text(q.phone,13,MUTED,false));if(!detailView&&!q.address.isEmpty())add(info,text(q.address,13,MUTED,false));weight(customer,info);add(body,customer);gap(body,10);
        LinearLayout table=column();table.setBackground(shape(0xff0d1824,0xff070f19,13,true));table.setClipToOutline(true);
        LinearLayout header=column();header.setBackgroundColor(0xff0f1c29);tablePair(header,"Ürün / Hizmet","Tutar",true,TEXT,35);add(table,header);
        for(Line l:q.lines){tablePair(table,l.name+" ("+l.qty+" adet)",Money.format(l.amount()),false,TEXT,28);line(table);}add(body,table);gap(body,10);
        LinearLayout totals=column();totals.setBackground(shape(0xff101d2a,0xff0a1521,13,true));totals.setClipToOutline(true);gap(totals,5);
        tablePair(totals,"Ara Toplam",Money.format(q.subtotal()),true,TEXT,26);tablePair(totals,"İndirim","−"+Money.format(q.discount),true,GREEN,26);tablePair(totals,"KDV (%"+q.vat+")",Money.format(q.tax()),false,TEXT,26);gap(totals,6);line(totals);
        LinearLayout r=row();r.setBackground(shape(0xff0b3057,0xff08223e,0,false));pad(r,14,12);r.setMinimumHeight(dp(44));weight(r,text("Genel Toplam",16,TEXT,true));r.addView(text(Money.format(q.total()),19,0xff70c0ff,true));add(totals,r);add(body,totals);
        if(!detailView){gap(body,12);add(body,text("Geçerlilik: "+q.validity+" gün",13,MUTED,false));if(!q.notes.isEmpty()){gap(body,6);add(body,text(q.notes,14,TEXT,false));}}
    }
    private void reports(){
        begin("reports","Raporlar");
        chips(body,new String[]{"Bu Ay","3 Ay","1 Yıl","Özel"},reportRange,s->{if("Özel".equals(s))selectReportPeriod();else{reportRange=s;reports();}});
        Calendar start=Calendar.getInstance();start.set(Calendar.DAY_OF_MONTH,1);start.set(Calendar.HOUR_OF_DAY,0);start.set(Calendar.MINUTE,0);start.set(Calendar.SECOND,0);start.set(Calendar.MILLISECOND,0);
        int months="3 Ay".equals(reportRange)?3:"1 Yıl".equals(reportRange)?12:1;
        
        start.add(Calendar.MONTH,-(months-1));long after="Özel".equals(reportRange)?reportFrom:start.getTimeInMillis();long before="Özel".equals(reportRange)?reportUntil:Long.MAX_VALUE;
        long revenue=0,profit=0;Map<String,Integer> sold=new HashMap<>();int approved=0;
        for(Quote q:data.quotes)if("Onaylandı".equals(q.status)&&q.created>=after&&q.created<before){approved++;revenue+=Money.net(q.subtotal(),q.discount);profit+=q.profit();for(Line l:q.lines)sold.put(l.name,sold.getOrDefault(l.name,0)+l.qty);}
        LinearLayout r=row();weight(r,stat("coins","Ciro",Money.format(revenue),GREEN));gap(r,10);weight(r,stat("chart","Kâr",Money.format(profit),PURPLE));add(body,r);gap(body,12);
        LinearLayout chart=column();card(chart);add(chart,text("Aylık Ciro",17,TEXT,true));gap(chart,10);
        long[] trend=new long[6];String[] labels=new String[6];Calendar cal=Calendar.getInstance();cal.set(Calendar.DAY_OF_MONTH,1);cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);cal.add(Calendar.MONTH,-5);
        for(int i=0;i<6;i++){long first=cal.getTimeInMillis();labels[i]=new SimpleDateFormat("MMM",Money.TR).format(cal.getTime());cal.add(Calendar.MONTH,1);long last=cal.getTimeInMillis();for(Quote q:data.quotes)if("Onaylandı".equals(q.status)&&q.created>=first&&q.created<last)trend[i]+=Money.net(q.subtotal(),q.discount);}
        chart.addView(new Trend(trend,labels),new LinearLayout.LayoutParams(-1,dp(155)));add(body,chart);gap(body,12);
        LinearLayout top=column();card(top);LinearLayout best=row();best.addView(new Glyph("trophy",GOLD),new LinearLayout.LayoutParams(dp(22),dp(22)));gap(best,9);best.addView(text("En Çok Satılan Ürünler",17,TEXT,true));add(top,best);gap(top,12);
        List<Map.Entry<String,Integer>> ranking=new ArrayList<>(sold.entrySet());ranking.sort((x,y)->Integer.compare(y.getValue(),x.getValue()));if(ranking.isEmpty())add(top,text("Seçilen dönemde onaylanan teklif yok.",13,MUTED,false));
        for(int i=0;i<Math.min(8,ranking.size());i++){Map.Entry<String,Integer> item=ranking.get(i);pair(top,item.getKey(),item.getValue()+" adet",TEXT,false);if(i<ranking.size()-1){line(top);gap(top,8);}}
        add(body,top);
    }
    private void selectReportPeriod(){
        choose("Rapor Dönemi",new String[]{"Tüm zamanlar","Tarih aralığı seç"},i->{
            if(i==0){reportRange="Özel";reportFrom=0;reportUntil=Long.MAX_VALUE;reports();return;}
            Calendar now=Calendar.getInstance();
            datePanel("Başlangıç Tarihi",now,from->datePanel("Bitiş Tarihi",now,until->{Calendar end=(Calendar)until.clone();end.add(Calendar.DATE,1);if(end.getTimeInMillis()<=from.getTimeInMillis()){toast("Bitiş tarihi başlangıçtan önce olamaz.");return;}reportFrom=from.getTimeInMillis();reportUntil=end.getTimeInMillis();reportRange="Özel";reports();}));
        });
    }
    private void datePanel(String title,Calendar initial,Consumer<Calendar> accepted){
        LinearLayout content=column();Calendar[] chosen={(Calendar)initial.clone()};Calendar[] month={(Calendar)initial.clone()};month[0].set(Calendar.DAY_OF_MONTH,1);
        EditText date=field("Tarih (GG.AA.YYYY)",new SimpleDateFormat("dd.MM.yyyy",Money.TR).format(chosen[0].getTime()),InputType.TYPE_CLASS_DATETIME|InputType.TYPE_DATETIME_VARIATION_DATE,content);
        LinearLayout grid=column();add(content,grid);Runnable[] redraw=new Runnable[1];redraw[0]=()->{
            grid.removeAllViews();LinearLayout nav=row();nav.addView(square("back","Önceki ay",()->{month[0].add(Calendar.MONTH,-1);redraw[0].run();}),new LinearLayout.LayoutParams(dp(42),dp(42)));TextView label=text(new SimpleDateFormat("MMMM yyyy",Money.TR).format(month[0].getTime()),15,TEXT,true);label.setGravity(Gravity.CENTER);weight(nav,label);nav.addView(square("next","Sonraki ay",()->{month[0].add(Calendar.MONTH,1);redraw[0].run();}),new LinearLayout.LayoutParams(dp(42),dp(42)));add(grid,nav);
            LinearLayout weekdays=row();for(String d:new String[]{"Pt","Sa","Ça","Pe","Cu","Ct","Pa"}){TextView t=text(d,11,MUTED,true);t.setGravity(Gravity.CENTER);weight(weekdays,t);}add(grid,weekdays);gap(grid,5);
            int offset=(month[0].get(Calendar.DAY_OF_WEEK)+5)%7,days=month[0].getActualMaximum(Calendar.DAY_OF_MONTH);for(int week=0;week<6;week++){if(week*7-offset>=days)break;LinearLayout r=row();for(int i=0;i<7;i++){int day=week*7+i-offset+1;TextView t=text(day<1||day>days?"":String.valueOf(day),13,TEXT,false);t.setGravity(Gravity.CENTER);if(day>=1&&day<=days){boolean active=chosen[0].get(Calendar.YEAR)==month[0].get(Calendar.YEAR)&&chosen[0].get(Calendar.MONTH)==month[0].get(Calendar.MONTH)&&chosen[0].get(Calendar.DAY_OF_MONTH)==day;ripple(t,active,10);click(t,()->{chosen[0]=(Calendar)month[0].clone();chosen[0].set(Calendar.DAY_OF_MONTH,day);date.setText(new SimpleDateFormat("dd.MM.yyyy",Money.TR).format(chosen[0].getTime()));redraw[0].run();});t.setContentDescription(String.valueOf(day));}LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(0,dp(34),1);cell.setMargins(dp(2),dp(2),dp(2),dp(2));r.addView(t,cell);}add(grid,r);}
        };redraw[0].run();final Dialog[] holder=new Dialog[1];holder[0]=panel(title,content,"Vazgeç","Seç",()->{try{String v=value(date);if(!v.matches("[0-9]{2}[.][0-9]{2}[.][0-9]{4}"))throw new IllegalArgumentException();SimpleDateFormat f=new SimpleDateFormat("dd.MM.yyyy",Money.TR);f.setLenient(false);Calendar day=Calendar.getInstance();day.setTime(f.parse(v));holder[0].dismiss();accepted.accept(day);return true;}catch(Exception ex){toast("Geçerli bir tarih girin (GG.AA.YYYY).");return false;}});
    }
    private void settings(){
        begin("settings","Ayarlar");section("Firma Bilgileri");
        EditText phone=field("Telefon",data.phone,PHONE,body),email=field("E-posta",data.email,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,body),address=field("Adres",data.address,MULTI,body);
        add(body,button("Firma Bilgilerini Kaydet","check",true,()->{data.phone=value(phone);data.email=value(email);data.address=value(address);hideKeyboard();if(saved())toast("Firma bilgileri kaydedildi.");}));gap(body,20);section("Ürün Kataloğu");
        add(body,text("Hazır katalog: Dahua, Hikvision, HiLook ve Uniview. Ürün verileri CC0; kişisel fiyatların ve tekliflerin korunur.",13,MUTED,false));gap(body,10);
        if(catalogSnapshot!=null)add(body,text(catalogSnapshot.items.size()+" ürün • "+new SimpleDateFormat("dd.MM.yyyy",Money.TR).format(new Date(catalogSnapshot.updated)),12,MUTED,false));
        add(body,button("Kataloğu Güncelle","box",true,()->{requestCatalog(true);toast(catalogBusy?"Katalog güncelleniyor…":"Katalog güncelleme başlatılamadı.");}));gap(body,10);
        add(body,button("Türkiye fiyat listeleri","file",false,()->choose("Fiyat listeleri",new String[]{"Dahua — PDS","Uniview — PDS","Hikvision / HiLook — Simcom (eski fiyatlar)"},i->openCatalogSource(new String[]{"https://www.pdselektronik.com.tr/fiyat-listeleri/","https://www.pdselektronik.com.tr/fiyat-listeleri/","https://www.simcom.com.tr/fiyat-listeleri.html"}[i]))));gap(body,10);
        add(body,button("Katalog veri kaynağı","file",false,()->openCatalogSource(Catalog.BASE+"/api/")));
    }
    private File makePdf(Quote q) throws IOException {
        File folder=new File(a.getCacheDir(),"quotes");if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("PDF klasörü açılamadı.");
        File file=new File(folder,q.number+"-"+q.id+".pdf");
        PdfDocument doc=new PdfDocument();
        try{
            int page=1,index=0;boolean first=true;
            while(true){
                PdfDocument.Page p=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,page).create());Canvas c=p.getCanvas();
                Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);c.drawColor(PAPER);
                pdfWaves(c,0,595,41,false);pdfBrand(c,22,15,265,137);
                pdfText(c,"Teklif No: "+q.number,568,92,15,0xff121923,true,Paint.Align.RIGHT);
                pdfText(c,"Tarih: "+date(q.created),568,115,13,0xff121923,true,Paint.Align.RIGHT);
                pdfText(c,"Geçerlilik: "+q.validity+" Gün",568,136,13,0xff121923,true,Paint.Align.RIGHT);
                int y=199;
                if(first){y=pdfWrap(c,"Sayın "+q.customer+",",28,y,539,15,0xff142031,true,3);y=pdfWrap(c,"Kamera güvenlik sistemi kurulum teklifimiz aşağıda sunulmuştur.",28,y+9,480,14,0xff142031,false,2)+12;}
                else y=pdfWrap(c,"Fiyat teklifi • Devam",32,y,531,12,NAVY,true,1)+8;
                paint.setColor(NAVY);c.drawRoundRect(26,y,570,y+34,4,4,paint);
                pdfText(c,"Ürün / Hizmet",37,y+22,13,WHITE,true,Paint.Align.LEFT);pdfText(c,"Adet",337,y+22,13,WHITE,true,Paint.Align.RIGHT);pdfText(c,"Birim Fiyat",443,y+22,13,WHITE,true,Paint.Align.RIGHT);pdfText(c,"Tutar",557,y+22,13,WHITE,true,Paint.Align.RIGHT);y+=34;
                while(index<q.lines.size()&&y+32<=520){Line l=q.lines.get(index++);paint.setColor(index%2==0?0xffedf3fa:WHITE);c.drawRect(26,y,570,y+32,paint);pdfWrap(c,l.name,37,y+12,260,11,0xff111827,false,2);pdfText(c,String.valueOf(l.qty),337,y+21,12,0xff111827,false,Paint.Align.RIGHT);pdfText(c,Money.format(l.price),443,y+21,12,0xff111827,false,Paint.Align.RIGHT);pdfText(c,Money.format(l.amount()),557,y+21,12,0xff111827,true,Paint.Align.RIGHT);paint.setColor(0xffd5e0eb);c.drawLine(26,y+32,570,y+32,paint);y+=32;}
                boolean last=index==q.lines.size();
                if(last){y+=22;pdfText(c,"Ara Toplam",335,y,14,0xff111827,true,Paint.Align.LEFT);pdfText(c,Money.format(q.subtotal()),557,y,14,0xff111827,true,Paint.Align.RIGHT);y+=22;pdfText(c,"İndirim",335,y,14,0xff111827,true,Paint.Align.LEFT);pdfText(c,"−"+Money.format(q.discount),557,y,14,0xff08733e,true,Paint.Align.RIGHT);y+=22;pdfText(c,"KDV (%"+q.vat+")",335,y,14,0xff111827,true,Paint.Align.LEFT);pdfText(c,Money.format(q.tax()),557,y,14,0xff111827,true,Paint.Align.RIGHT);y+=9;paint.setColor(BLUE_DARK);c.drawRoundRect(245,y,570,y+43,9,9,paint);pdfText(c,"Genel Toplam",263,y+28,17,WHITE,true,Paint.Align.LEFT);pdfText(c,Money.format(q.total()),557,y+28,17,WHITE,true,Paint.Align.RIGHT);y+=50;}
                // Notes use additional pages if the text needs more space.
                if(last){pdfFooter(c,q,page);doc.finishPage(p);page++;if(!q.notes.trim().isEmpty()){List<String> noteLines=pdfLines(q.notes,531,11,false);int ni=0;while(ni<noteLines.size()){PdfDocument.Page np=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,page).create());Canvas nc=np.getCanvas();nc.drawColor(PAPER);pdfWaves(nc,0,595,32,false);pdfBrand(nc,32,45,172,88);pdfText(nc,q.number+" • Notlar",563,61,12,NAVY,true,Paint.Align.RIGHT);int ny=160;while(ni<noteLines.size()&&ny<667){pdfText(nc,noteLines.get(ni++),32,ny,11,0xff142031,false,Paint.Align.LEFT);ny+=17;}pdfFooter(nc,q,page);doc.finishPage(np);page++;}}break;}
                pdfFooter(c,q,page);doc.finishPage(p);first=false;page++;
            }
            try(FileOutputStream out=new FileOutputStream(file)){doc.writeTo(out);}return file;
        }finally{doc.close();}
    }
    private void pdfFooter(Canvas c,Quote q,int page){
        pdfText(c,"Teklif geçerlilik süresi "+q.validity+" gündür.",28,690,13,0xff142031,false,Paint.Align.LEFT);
        pdfText(c,"Bizi tercih ettiğiniz için teşekkür ederiz.",28,712,13,0xff142031,false,Paint.Align.LEFT);
        pdfWaves(c,723,595,52,true);
        Paint blue=new Paint();blue.setColor(0xff07346c);c.drawRect(0,775,595,842,blue);
        String contact=String.join("  •  ",nonempty(data.phone,data.email,data.address));
        if(!contact.isEmpty())pdfWrap(c,contact,25,806,545,11,WHITE,true,2);
        pdfText(c,String.valueOf(page),573,833,9,WHITE,false,Paint.Align.RIGHT);
    }
    private List<String> nonempty(String... s){List<String> r=new ArrayList<>();for(String x:s)if(!x.trim().isEmpty())r.add(x.trim());return r;}
    private void pdf(Quote q){
        begin("pdf","Teklif PDF Önizleme");body.setPadding(dp(10),0,dp(10),dp(10));try{File f=makePdf(q);headerAction("share","PDF Paylaş",()->shareFile(f));try(PdfRenderer renderer=new PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY))){for(int i=0;i<renderer.getPageCount();i++){try(PdfRenderer.Page page=renderer.openPage(i)){int width=Math.min(1200,Math.max(400,a.getResources().getDisplayMetrics().widthPixels-dp(28)));int height=width*page.getHeight()/page.getWidth();Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);bitmap.eraseColor(WHITE);page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);ImageView image=new ImageView(a);image.setAdjustViewBounds(true);image.setImageBitmap(bitmap);add(body,image);gap(body,12);}}} }catch(Exception ex){add(body,empty("PDF oluşturulamadı: "+ex.getMessage(),null,null));}
    }
    private void share(Quote q){try{shareFile(makePdf(q));}catch(Exception ex){toast("PDF oluşturulamadı.");}}
    private void shareFile(File file){
        Uri uri=Uri.parse("content://com.anka.teklif.quotes/"+file.getName());Intent i=new Intent(Intent.ACTION_SEND);i.setType("application/pdf");i.putExtra(Intent.EXTRA_STREAM,uri);i.setClipData(ClipData.newRawUri(file.getName(),uri));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{a.startActivity(Intent.createChooser(i,"Teklifi Paylaş"));}catch(Exception ex){toast("Paylaşım uygulaması bulunamadı.");}
    }
    private Paint pdfPaint(float size,int color,boolean bold,Paint.Align align){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setTextSize(size);p.setColor(color);p.setTypeface(Typeface.create(FONT,bold?Typeface.BOLD:Typeface.NORMAL));p.setTextAlign(align);return p;}
    private void pdfText(Canvas c,String t,float x,float y,float size,int color,boolean bold,Paint.Align align){c.drawText(t,x,y,pdfPaint(size,color,bold,align));}
    private List<String> pdfLines(String value,float width,float size,boolean bold){
        Paint p=pdfPaint(size,TEXT,bold,Paint.Align.LEFT);List<String> result=new ArrayList<>();
        for(String paragraph:value.split("\\n",-1)){String rest=paragraph.trim();if(rest.isEmpty()){result.add("");continue;}while(!rest.isEmpty()){int count=p.breakText(rest,true,width,null);if(count<=0)count=1;int cut=count;if(count<rest.length()){int space=rest.lastIndexOf(' ',count);if(space>0)cut=space;}result.add(rest.substring(0,cut).trim());rest=rest.substring(cut).trim();}}return result;
    }
    private int pdfWrap(Canvas c,String t,int x,int y,float width,float size,int color,boolean bold,int max){
        List<String> lines=pdfLines(t,width,size,bold);Paint p=pdfPaint(size,color,bold,Paint.Align.LEFT);int limit=Math.min(max,lines.size());for(int i=0;i<limit;i++){String s=lines.get(i);if(i==limit-1&&lines.size()>limit){while(!s.isEmpty()&&p.measureText(s+"…")>width)s=s.substring(0,s.length()-1);s+="…";}c.drawText(s,x,y,p);y+=Math.round(size+4);}return y;
    }
    private void pdfBrand(Canvas c,float x,float y,float w,float h){
        float markW=w*.64f,markH=h*.56f;paintMark(c,x+(w-markW)/2,y,markW,markH,NAVY);
        Paint p=pdfPaint(h*.29f,NAVY,true,Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));c.drawText("ANKA",x+w/2,y+h*.80f,p);
        pdfText(c,"GÜVENLİK SİSTEMLERİ",x+w/2,y+h*.96f,h*.125f,NAVY,true,Paint.Align.CENTER);
    }
    private void pdfWaves(Canvas c,float top,float width,float height,boolean bottom){c.save();c.translate(0,top);if(!bottom){c.translate(width,0);c.scale(-1,-1);c.translate(0,-height);width*=.65f;}waves(c,width,height,true);c.restore();}
    private class Trend extends View {
        final long[] values;final String[] labels;Trend(long[] v,String[] l){super(a);values=v;labels=l;setContentDescription("Son altı ayın onaylanan teklif cirosu");}
        @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),left=dp(35),top=dp(12),right=w-dp(7),base=h-dp(25);long max=10000;for(long v:values)max=Math.max(max,v);long tickUnit=100;while(tickUnit<max/4&&tickUnit<Long.MAX_VALUE/10)tickUnit*=10;max=Math.max(tickUnit*4,((max+tickUnit*4-1)/(tickUnit*4))*tickUnit*4);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStrokeWidth(dp(1));for(int i=0;i<=4;i++){float y=base-(base-top)*i/4;p.setColor(BORDER);c.drawLine(left,y,right,y,p);pdfText(c,i==0?"0":(max/100.0*i/4>=1000?String.format(Money.TR,"%.0fK",(max/100000.0)*i/4):String.format(Money.TR,"%.0f",(max/100.0)*i/4)),left-dp(4),y+dp(3),dp(9),MUTED,false,Paint.Align.RIGHT);}
            Path area=new Path(),line=new Path();for(int i=0;i<values.length;i++){float x=left+(right-left)*i/(values.length-1);float y=base-(base-top)*values[i]/max;if(i==0){line.moveTo(x,y);area.moveTo(x,base);area.lineTo(x,y);}else{line.lineTo(x,y);area.lineTo(x,y);}pdfText(c,labels[i],x,base+dp(17),dp(10),MUTED,false,Paint.Align.CENTER);}area.lineTo(right,base);area.close();p.setShader(new LinearGradient(0,top,0,base,0x772b87ff,0x08087cff,Shader.TileMode.CLAMP));p.setStyle(Paint.Style.FILL);c.drawPath(area,p);p.setShader(null);p.setColor(BLUE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));c.drawPath(line,p);p.setStyle(Paint.Style.FILL);for(int i=0;i<values.length;i++)c.drawCircle(left+(right-left)*i/(values.length-1),base-(base-top)*values[i]/max,dp(3),p);
        }
    }
    private class Glyph extends View{final String type;final int color;Glyph(String type,int color){super(a);this.type=type;this.color=color;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}@Override protected void onDraw(Canvas c){float d=Math.min(getWidth(),getHeight());drawGlyph(c,(getWidth()-d)/2,(getHeight()-d)/2,d,type,color);}}
    private class GlyphDrawable extends android.graphics.drawable.Drawable{final String kind;GlyphDrawable(String k){kind=k;}@Override public void draw(Canvas c){Rect b=getBounds();drawGlyph(c,b.left,b.top,Math.min(b.width(),b.height()),kind,MUTED);}@Override public int getIntrinsicWidth(){return dp(22);}@Override public int getIntrinsicHeight(){return dp(22);}@Override public void setAlpha(int alpha){}@Override public void setColorFilter(ColorFilter f){}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}}
    private void drawGlyph(Canvas c,float x,float y,float size,String type,int color){
        c.save();c.translate(x,y);c.scale(size/24,size/24);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);Path path=new Path();
        switch(type){
            case "plus":c.drawLine(5,12,19,12,p);c.drawLine(12,5,12,19,p);break;
            case "back":c.drawLine(4,12,20,12,p);path.moveTo(10,5);path.lineTo(3,12);path.lineTo(10,19);c.drawPath(path,p);break;
            case "next":c.drawLine(4,12,20,12,p);path.moveTo(14,5);path.lineTo(21,12);path.lineTo(14,19);c.drawPath(path,p);break;
            case "menu":for(int i=0;i<3;i++)c.drawLine(4,6+i*6,20,6+i*6,p);break;
            case "bell":path.moveTo(5,17);path.lineTo(7,14);path.lineTo(7,9);path.cubicTo(7,2,17,2,17,9);path.lineTo(17,14);path.lineTo(20,17);path.close();c.drawPath(path,p);c.drawArc(9,16,15,22,0,180,false,p);break;
            case "check":p.setStyle(Paint.Style.FILL);p.setColor(0xff075338);c.drawCircle(12,12,11,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f);p.setColor(color);path.moveTo(6.7f,12);path.lineTo(10.2f,15.5f);path.lineTo(17.7f,8);c.drawPath(path,p);break;
            case "clock":c.drawCircle(12,12,10,p);c.drawLine(12,5,12,12,p);c.drawLine(12,12,17,14,p);break;
            case "coins":p.setStyle(Paint.Style.FILL);c.drawOval(3,2,21,9,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.3f);c.drawArc(3,6,21,14,0,180,false,p);c.drawArc(3,11,21,19,0,180,false,p);c.drawArc(3,16,21,23,0,180,false,p);c.drawLine(3,6,3,19,p);c.drawLine(21,6,21,19,p);break;
            case "file":path.moveTo(5,2);path.lineTo(14,2);path.lineTo(20,8);path.lineTo(20,22);path.lineTo(5,22);path.close();path.moveTo(14,2);path.lineTo(14,8);path.lineTo(20,8);c.drawPath(path,p);c.drawLine(8,12,17,12,p);c.drawLine(8,16,17,16,p);break;
            case "connector":c.drawRoundRect(7,5,17,19,1.5f,1.5f,p);c.drawRect(5,8,7,16,p);c.drawRect(17,8,19,16,p);c.drawLine(12,2,12,5,p);c.drawLine(12,19,12,22,p);c.drawLine(10,9,14,9,p);c.drawLine(10,12,14,12,p);c.drawLine(10,15,14,15,p);break;
            case "networkSwitch":c.drawRoundRect(1.5f,5,22.5f,19,2,2,p);c.drawLine(4,8,20,8,p);for(int i=0;i<5;i++){float portX=3.5f+i*3.5f;c.drawRoundRect(portX,11,portX+2.5f,15,0.5f,0.5f,p);}c.drawCircle(19.5f,17,0.8f,p);break;
            case "coaxCable":c.drawArc(2,4,22,20,205,290,false,p);c.drawArc(5,7,19,17,205,290,false,p);c.drawRoundRect(2,2,7,7,1,1,p);c.drawRoundRect(17,17,22,22,1,1,p);c.drawLine(4.5f,3,4.5f,6,p);c.drawLine(19.5f,18,19.5f,21,p);break;
            case "ethernetCable":path.moveTo(3,5);path.cubicTo(3,1,10,1,10,5);path.lineTo(10,12);path.cubicTo(10,17,17,17,17,12);path.lineTo(17,8);path.cubicTo(17,4,22,4,22,8);c.drawPath(path,p);c.drawRoundRect(1,2,6,7,1,1,p);c.drawRoundRect(19,6,23,11,1,1,p);for(int j=0;j<4;j++)c.drawLine(2+j,3,2+j,5,p);break;
            case "videoBalun":c.drawRoundRect(3,7,21,17,2,2,p);c.drawLine(3,12,0,12,p);c.drawLine(21,12,24,12,p);c.drawLine(8,9,8,15,p);c.drawLine(12,9,12,15,p);c.drawLine(16,9,16,15,p);break;
            case "cameraBracket":c.drawRoundRect(3,4,21,10,2,2,p);path.moveTo(7,10);path.lineTo(7,18);path.lineTo(17,18);path.lineTo(17,10);c.drawPath(path,p);c.drawCircle(12,18,2,p);break;
            case "powerMale":c.drawRoundRect(3,8,17,16,2,2,p);c.drawLine(17,10,22,10,p);c.drawLine(17,14,22,14,p);c.drawCircle(22,12,1.3f,p);break;
            case "powerFemale":c.drawRoundRect(3,8,21,16,2,2,p);c.drawCircle(17,12,2.5f,p);c.drawCircle(17,12,0.8f,p);break;
            case "powerSplitter":c.drawLine(3,12,10,12,p);c.drawLine(10,12,17,6,p);c.drawLine(10,12,17,18,p);c.drawCircle(19,5,2,p);c.drawCircle(19,19,2,p);break;
            case "bncScrew":c.drawRoundRect(5,7,19,17,2,2,p);for(int stripeY=9;stripeY<16;stripeY+=3)c.drawLine(8,stripeY,16,stripeY,p);c.drawLine(19,10,22,10,p);c.drawLine(19,14,22,14,p);break;
            case "bncSpring":c.drawRoundRect(5,7,19,17,2,2,p);for(int stripeY=9;stripeY<16;stripeY+=3)c.drawLine(8,stripeY,16,stripeY,p);c.drawLine(19,12,23,12,p);break;
            case "bncCrimp":c.drawRoundRect(5,7,19,17,2,2,p);c.drawLine(8,7,8,17,p);c.drawLine(16,7,16,17,p);c.drawLine(19,12,23,12,p);break;
            case "bncSolder":c.drawRoundRect(5,7,19,17,2,2,p);c.drawLine(8,12,16,12,p);c.drawLine(12,3,12,7,p);c.drawCircle(12,3,1,p);break;
            case "bncFemale":c.drawRoundRect(4,7,20,17,2,2,p);c.drawCircle(12,12,3,p);break;
            case "bncJoin":c.drawRoundRect(2,8,22,16,3,3,p);c.drawLine(12,8,12,16,p);c.drawCircle(4,12,1,p);c.drawCircle(20,12,1,p);break;
            case "rj45":c.drawRoundRect(4,5,20,19,2,2,p);for(int j=0;j<8;j++)c.drawLine(6+j*1.7f,2,6+j*1.7f,7,p);c.drawLine(7,13,17,13,p);break;
            case "boxSquare":c.drawRect(3,4,21,20,p);c.drawCircle(12,12,3,p);break;
            case "boxRound":c.drawCircle(12,12,9,p);c.drawCircle(12,12,3,p);break;
            case "boxWater":c.drawRoundRect(3,4,21,20,5,5,p);c.drawLine(12,7,12,17,p);c.drawCircle(12,17,2,p);break;
            case "mountPole":c.drawLine(5,3,5,21,p);c.drawRoundRect(8,7,20,17,2,2,p);c.drawLine(5,12,8,12,p);break;
            case "mountCorner":path.moveTo(4,20);path.lineTo(4,5);path.lineTo(20,5);path.lineTo(20,9);path.lineTo(8,9);path.lineTo(8,20);path.close();c.drawPath(path,p);break;
            case "powerAdapter":c.drawRoundRect(6,5,18,16,2,2,p);c.drawLine(9,2,9,5,p);c.drawLine(15,2,15,5,p);path.moveTo(12,16);path.lineTo(12,19);path.lineTo(20,19);path.lineTo(20,22);c.drawPath(path,p);break;
            case "mount":c.drawRect(3,4,7,20,p);path.moveTo(7,8);path.lineTo(18,8);path.lineTo(18,12);path.lineTo(13,12);path.lineTo(13,17);c.drawPath(path,p);c.drawOval(9,15,20,20,p);break;
            case "box":path.moveTo(12,2);path.lineTo(22,8);path.lineTo(22,17);path.lineTo(12,22);path.lineTo(2,17);path.lineTo(2,8);path.close();path.moveTo(2,8);path.lineTo(12,14);path.lineTo(22,8);path.moveTo(12,14);path.lineTo(12,22);c.drawPath(path,p);break;
            case "user":case "users":c.drawCircle(10,7,4,p);path.moveTo(2,21);path.lineTo(2,19);path.cubicTo(2,15,5,13,10,13);path.cubicTo(15,13,18,15,18,19);path.lineTo(18,21);path.close();c.drawPath(path,p);if("users".equals(type)){c.drawArc(14,3,22,11,-85,160,false,p);path.reset();path.moveTo(18,13);path.cubicTo(22,14,23,17,23,21);c.drawPath(path,p);}break;
            case "chart":p.setStyle(Paint.Style.FILL);c.drawRoundRect(3,14,7,22,1,1,p);c.drawRoundRect(10,8,14,22,1,1,p);c.drawRoundRect(17,2,21,22,1,1,p);break;
            case "share":c.drawLine(7,12,17,5,p);c.drawLine(7,12,17,19,p);c.drawCircle(5,12,3,p);c.drawCircle(19,4,3,p);c.drawCircle(19,20,3,p);break;
            case "edit":c.drawRoundRect(3,5,19,21,2,2,p);path.moveTo(8,16);path.lineTo(9,12);path.lineTo(19,2);path.lineTo(22,5);path.lineTo(12,15);path.close();c.drawPath(path,p);break;
            case "chevron":path.moveTo(7,9);path.lineTo(12,14);path.lineTo(17,9);c.drawPath(path,p);break;
            case "trophy":path.moveTo(6,3);path.lineTo(18,3);path.lineTo(17,10);path.cubicTo(16,14,8,14,7,10);path.close();c.drawPath(path,p);c.drawArc(1,3,9,12,90,180,false,p);c.drawArc(15,3,23,12,-90,180,false,p);c.drawLine(12,14,12,20,p);c.drawLine(6,21,18,21,p);break;
            case "more":p.setStyle(Paint.Style.FILL);for(int i=0;i<3;i++)c.drawCircle(12,5+7*i,1.8f,p);break;
            case "search":c.drawCircle(10,10,6.5f,p);c.drawLine(15,15,21,21,p);break;
            default:c.drawCircle(12,12,9,p);
        }c.restore();
    }
}

