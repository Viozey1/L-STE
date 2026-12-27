package com.anka.teklif;

import android.app.Activity;
import android.app.AlertDialog;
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
    static final int RADIUS=15, SPACE=15;
    static final float REF_WIDTH=372f, REF_HEIGHT=620f, HERO_HEIGHT=177f;
    static final String FONT="sans-serif-condensed";
    private final Map<String,Bitmap> referenceArt=new HashMap<>();
    private LinearLayout headerRow;
    private boolean productSearchOpen=false;
    private long reportFrom=0,reportUntil=Long.MAX_VALUE;
    private final Activity a; private final Store data;
    private LinearLayout root, body;
    private String screen="home", productCategory="Tümü", wizardCategory="Tümü", quoteFilter="Tümü", reportRange="Bu Ay";
    private int step=0;
    private Quote draft,selected;
    private EditText wizardName,wizardPhone,wizardAddress,wizardDiscount,wizardVat,wizardValidity,wizardNotes;
    private boolean editing=false;
    AnkaUi(Activity a, Store data){this.a=a;this.data=data;this.BG=a.getColor(R.color.anka_background);this.BLUE=a.getColor(R.color.anka_accent);loadReferenceArt();}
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
    // All dimensions are proportions of the 372-pixel interior of the supplied design.
    private float scale(){return Math.min(a.getResources().getDisplayMetrics().widthPixels/REF_WIDTH,a.getResources().getDisplayMetrics().density*1.45f);}
    private int dp(float v){return Math.round(v*scale());}
    private void loadReferenceArt(){
        try(BufferedReader in=new BufferedReader(new InputStreamReader(a.getAssets().open("reference_art.txt"),java.nio.charset.StandardCharsets.UTF_8))){
            String entry;while((entry=in.readLine())!=null){int split=entry.indexOf('=');if(split<1)continue;byte[] bytes=android.util.Base64.decode(entry.substring(split+1),android.util.Base64.DEFAULT);Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bitmap!=null)referenceArt.put(entry.substring(0,split),bitmap);}
        }catch(IOException ex){throw new IllegalStateException("ANKA tasarım varlıkları eksik",ex);}
    }
    private ImageView artwork(String name){ImageView image=new ImageView(a);image.setImageBitmap(referenceArt.get(name));image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return image;}
    private boolean drawArtwork(Canvas c,String name,float x,float y,float width,float height){Bitmap b=referenceArt.get(name);if(b==null)return false;Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);c.drawBitmap(b,null,new RectF(x,y,x+width,y+height),p);return true;}
    private class ReferenceStage extends ViewGroup{
        private final List<RectF> positions=new ArrayList<>();
        ReferenceStage(){super(a);}
        void place(View view,float x,float y,float w,float h){positions.add(new RectF(x,y,x+w,y+h));addView(view,new ViewGroup.LayoutParams(-2,-2));}
        private float y(float reference,int w,int h){float base=w/REF_WIDTH;float hero=HERO_HEIGHT*base;if(reference<=HERO_HEIGHT)return reference*base;return hero+(reference-HERO_HEIGHT)*(h-hero)/(REF_HEIGHT-HERO_HEIGHT);}
        @Override protected void onMeasure(int ws,int hs){
            int w=MeasureSpec.getSize(ws);int h=Math.max(MeasureSpec.getSize(hs),Math.round(w*REF_HEIGHT/REF_WIDTH));setMeasuredDimension(w,h);
            for(int i=0;i<getChildCount();i++){RectF p=positions.get(i);getChildAt(i).measure(MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(p.width()*w/REF_WIDTH)),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(y(p.bottom,w,h)-y(p.top,w,h))),MeasureSpec.EXACTLY));}
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){int w=r-l,h=b-t;for(int i=0;i<getChildCount();i++){RectF p=positions.get(i);int x=Math.round(p.left*w/REF_WIDTH),yy=Math.round(y(p.top,w,h));View v=getChildAt(i);v.layout(x,yy,x+v.getMeasuredWidth(),yy+v.getMeasuredHeight());}}
    }
    private LinearLayout column(){LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private LinearLayout paddedColumn(){LinearLayout v=column();v.setPadding(dp(SPACE),dp(SPACE),dp(SPACE),dp(SPACE));return v;}
    private GradientDrawable shape(int from,int to,int radius,boolean border){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{from,to});
        d.setCornerRadius(dp(radius));if(border)d.setStroke(dp(1),BORDER);return d;
    }
    private void card(LinearLayout v){v.setBackground(shape(SURFACE_TOP,SURFACE,RADIUS,true));v.setPadding(dp(12),dp(12),dp(12),dp(12));}
    private void ripple(View v,boolean primary,int rad){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35ffffff),shape(primary?BLUE:SURFACE_TOP,primary?BLUE_DARK:SURFACE,rad,!primary),null));
    }
    private TextView text(String value,float size,int color,boolean bold){
        TextView t=new TextView(a);t.setText(value);t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,dp(size)*a.getResources().getConfiguration().fontScale);t.setTextColor(color);t.setFontFeatureSettings("tnum");
        t.setTypeface(Typeface.create(FONT,bold?Typeface.BOLD:Typeface.NORMAL));t.setIncludeFontPadding(false);t.setLineSpacing(dp(1),1);return t;
    }
    private TextView title(String value){return text(value,21,TEXT,true);}
    private void add(LinearLayout parent,View child){parent.addView(child,new LinearLayout.LayoutParams(-1,-2));}
    private void gap(LinearLayout parent,int value){View v=new View(a);parent.addView(v,new LinearLayout.LayoutParams(parent.getOrientation()==LinearLayout.HORIZONTAL?dp(value):1,parent.getOrientation()==LinearLayout.VERTICAL?dp(value):1));}
    private void line(LinearLayout parent){View v=new View(a);v.setBackgroundColor(BORDER);parent.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void weight(LinearLayout row,View child){row.addView(child,new LinearLayout.LayoutParams(0,-2,1));}
    private void click(View v,Runnable run){v.setOnClickListener(x->run.run());v.setClickable(true);v.setFocusable(true);}
    private void pad(View v,int h,int vert){v.setPadding(dp(h),dp(vert),dp(h),dp(vert));}
    private View button(String label,String icon,boolean primary,Runnable action){
        LinearLayout box=row();box.setGravity(Gravity.CENTER);ripple(box,primary,15);pad(box,14,12);box.setMinimumHeight(dp(primary?46:43));
        if(icon!=null){box.addView(new Glyph(icon,primary?WHITE:BLUE),new LinearLayout.LayoutParams(dp(22),dp(22)));gap(box,9);}
        TextView t=text(label,16,TEXT,true);t.setGravity(Gravity.CENTER);box.addView(t,new LinearLayout.LayoutParams(-2,-2));click(box,action);box.setContentDescription(label);return box;
    }
    private View square(String icon,String desc,Runnable action){
        LinearLayout b=row();b.setGravity(Gravity.CENTER);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff),null,shape(WHITE,WHITE,12,false)));b.addView(new Glyph(icon,TEXT),new LinearLayout.LayoutParams(dp(23),dp(23)));b.setContentDescription(desc);click(b,action);return b;
    }
    private void begin(String key,String header){
        screen=key;root=column();root.setBackgroundColor(BG);root.setFitsSystemWindows(false);headerRow=null;
        a.setContentView(root);
        if(header!=null){headerRow=row();pad(headerRow,14,6);headerRow.setMinimumHeight(dp(55));headerRow.addView(square("back","Geri",()->back()),new LinearLayout.LayoutParams(dp(35),dp(43)));gap(headerRow,14);weight(headerRow,title(header));add(root,headerRow);}
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        body=column();body.setPadding(dp(SPACE),dp(6),dp(SPACE),dp(14));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void headerAction(String icon,String desc,Runnable action){if(headerRow!=null)headerRow.addView(square(icon,desc,action),new LinearLayout.LayoutParams(dp(38),dp(43)));}
    private void floatingAdd(String label,Runnable action){LinearLayout f=row();f.setGravity(Gravity.END);pad(f,20,14);TextView plus=text("+",38,WHITE,false);plus.setGravity(Gravity.CENTER);ripple(plus,true,40);plus.setContentDescription(label);click(plus,action);f.addView(plus,new LinearLayout.LayoutParams(dp(58),dp(58)));add(root,f);}
    private void footer(View v){LinearLayout f=column();f.setPadding(dp(SPACE),dp(8),dp(SPACE),dp(16));f.setBackgroundColor(BG);add(f,v);add(root,f);}
    private void section(String title){gap(body,8);add(body,text(title,18,TEXT,true));gap(body,10);}
    private View empty(String message,String action,Runnable run){LinearLayout b=column();card(b);b.setGravity(Gravity.CENTER);add(b,text(message,15,MUTED,false));if(run!=null){gap(b,14);add(b,button(action,"plus",true,run));}return b;}
    private void hideKeyboard(){View v=a.getCurrentFocus();if(v!=null){((InputMethodManager)a.getSystemService(Activity.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(),0);v.clearFocus();}}
    private void toast(String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
    private void confirm(String name,String message,Runnable yes){new AlertDialog.Builder(a).setTitle(name).setMessage(message).setNegativeButton("Vazgeç",null).setPositiveButton("Onayla",(d,w)->yes.run()).show();}
    private boolean saved(){if(data.save())return true;toast("Kayıt yapılamadı. Depolama alanını kontrol edin.");return false;}
    private EditText field(String label,String initial,int type,LinearLayout target){
        add(target,text(label,13,MUTED,true));gap(target,7);
        EditText e=input(initial,label,type);add(target,e);gap(target,14);return e;
    }
    private EditText input(String initial,String hint,int type){
        EditText e=new EditText(a);e.setText(initial);e.setHint(hint);e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,dp(16)*a.getResources().getConfiguration().fontScale);e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTypeface(Typeface.create(FONT,Typeface.NORMAL));
        e.setInputType(type);e.setSingleLine((type&InputType.TYPE_TEXT_FLAG_MULTI_LINE)==0);e.setBackground(shape(SURFACE_TOP,SURFACE,12,true));pad(e,14,10);e.setMinHeight(dp(44));e.setSelectAllOnFocus(false);return e;
    }
    private String value(EditText e){return e.getText().toString().trim();}
    private static final int TXT=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, NUM=InputType.TYPE_CLASS_NUMBER, DEC=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL, PHONE=InputType.TYPE_CLASS_PHONE, MULTI=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    private void pair(LinearLayout parent,String label,String val,int color,boolean bold){
        LinearLayout r=row();TextView l=text(label,14,TEXT,bold);weight(r,l);TextView t=text(val,14,color,bold);t.setGravity(Gravity.END);r.addView(t);add(parent,r);gap(parent,9);
    }
    private View badge(String s,int color){TextView t=text(s,12,color,true);t.setBackground(shape(color==GREEN?0xff00884c:color==GOLD?0xff5b4320:0xff602638,color==GREEN?0xff006c3e:color==GOLD?0xff493518:0xff48202b,20,false));t.setTextColor(color==GREEN?WHITE:color);pad(t,14,6);return t;}
    private void home(){
        screen="home";headerRow=null;root=column();root.setBackgroundColor(BG);a.setContentView(root);
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        ReferenceStage stage=new ReferenceStage();scroll.addView(stage,new ScrollView.LayoutParams(-1,-2));
        ImageView hero=artwork("hero");hero.setScaleType(ImageView.ScaleType.FIT_XY);hero.setContentDescription("ANKA Güvenlik Sistemleri");hero.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);stage.place(hero,0,0,372,177);
        View menu=new View(a);menu.setContentDescription("Ayarlar");click(menu,this::settings);stage.place(menu,8,6,48,52);
        View bell=new View(a);bell.setContentDescription("Bekleyen teklifler");click(bell,()->{quoteFilter="Bekliyor";quotes();});stage.place(bell,317,6,48,52);
        int approved=0,pending=0;long revenue=0;
        for(Quote q:data.quotes){if("Onaylandı".equals(q.status)){approved++;revenue+=Money.net(q.subtotal(),q.discount);}else if("Bekliyor".equals(q.status))pending++;}
        stage.place(homeStat("stat_file","Toplam Teklif",String.valueOf(data.quotes.size()),false),14,184,166,73);
        stage.place(homeStat("stat_check","Onaylanan",String.valueOf(approved),false),196,184,165,73);
        stage.place(homeStat("stat_clock","Bekleyen",String.valueOf(pending),false),14,269,166,73);
        stage.place(homeStat("stat_coins","Toplam Ciro",Money.format(revenue).replace(",00",""),true),196,269,165,73);
        LinearLayout create=row();create.setGravity(Gravity.CENTER);ripple(create,true,19);create.addView(new Glyph("plus",WHITE),new LinearLayout.LayoutParams(dp(27),dp(27)));gap(create,9);TextView label=text("Yeni Teklif Oluştur",20,WHITE,true);create.addView(label);create.setContentDescription("Yeni Teklif Oluştur");click(create,()->newQuote(null));stage.place(create,15,363,345,55);
        stage.place(homeTile("tile_box","Ürünler",this::products),15,437,166,78);
        stage.place(homeTile("tile_users","Müşteriler",this::customers),194,437,167,78);
        stage.place(homeTile("tile_file","Teklifler",()->{quoteFilter="Tümü";quotes();}),15,527,166,78);
        stage.place(homeTile("tile_chart","Raporlar",this::reports),194,527,167,78);
    }
    private View homeStat(String asset,String caption,String value,boolean currency){
        LinearLayout b=row();card(b);pad(b,12,8);
        b.addView(artwork(asset),new LinearLayout.LayoutParams(dp(37),dp(39)));gap(b,10);
        LinearLayout c=column();TextView title=text(caption,15,TEXT,false);title.setSingleLine(true);add(c,title);gap(c,4);TextView v=text(value,currency?21:23,TEXT,true);v.setSingleLine(true);v.setAutoSizeTextTypeUniformWithConfiguration(dp(13),dp(currency?21:23),1,android.util.TypedValue.COMPLEX_UNIT_PX);add(c,v);weight(b,c);return b;
    }
    private View homeTile(String asset,String label,Runnable action){
        LinearLayout b=column();b.setGravity(Gravity.CENTER);ripple(b,false,16);pad(b,6,5);
        b.addView(artwork(asset),new LinearLayout.LayoutParams(dp(36),dp(35)));gap(b,4);TextView t=text(label,16,TEXT,true);t.setGravity(Gravity.CENTER);add(b,t);b.setContentDescription(label);click(b,action);return b;
    }
    private View stat(String icon,String caption,String value,int color){
        LinearLayout b=column();b.setMinimumHeight(dp(82));b.setGravity(Gravity.CENTER_VERTICAL);b.setBackground(shape(color==GREEN?0xff073d2b:0xff302053,color==GREEN?0xff063123:0xff24173e,14,true));pad(b,13,10);
        LinearLayout top=row();top.addView(artwork("coins".equals(icon)?"report_coins":"report_chart"),new LinearLayout.LayoutParams(dp(25),dp(25)));gap(top,9);top.addView(text(caption,15,color,true));add(b,top);gap(b,5);add(b,text(value,21,WHITE,true));return b;
    }
    private View tile(String icon,String label,Runnable action){
        LinearLayout b=column();b.setGravity(Gravity.CENTER);ripple(b,false,RADIUS);pad(b,6,11);b.setMinimumHeight(dp(70));
        b.addView(artwork("file".equals(icon)?"detail_pdf":"share".equals(icon)?"detail_share":"detail_edit"),new LinearLayout.LayoutParams(dp(29),dp(29)));gap(b,4);TextView t=text(label,15,TEXT,true);t.setGravity(Gravity.CENTER);add(b,t);b.setContentDescription(label);click(b,action);return b;
    }
    private void chips(LinearLayout target,String[] options,String active,java.util.function.Consumer<String> on){
        HorizontalScrollView s=new HorizontalScrollView(a);s.setHorizontalScrollBarEnabled(false);
        LinearLayout r=row();for(String option:options){TextView t=text(option,14,TEXT,true);pad(t,16,9);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(38));ripple(t,option.equals(active),16);click(t,()->on.accept(option));r.addView(t);gap(r,8);}s.addView(r);add(target,s);gap(target,12);
    }
    private String[] cats(){String[] all=new String[CATEGORIES.length+1];all[0]="Tümü";System.arraycopy(CATEGORIES,0,all,1,CATEGORIES.length);return all;}
    private void search(LinearLayout target,String hint,java.util.function.Consumer<String> change){
        EditText e=input("",hint,InputType.TYPE_CLASS_TEXT);e.setCompoundDrawablesWithIntrinsicBounds(new GlyphDrawable("search"),null,null,null);e.setCompoundDrawablePadding(dp(10));
        e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int af){}public void onTextChanged(CharSequence s,int st,int before,int c){change.accept(s.toString());}public void afterTextChanged(Editable ed){}});
        add(target,e);gap(target,12);
    }
    private boolean matches(String text,String query){return text.toLowerCase(Money.TR).contains(query.trim().toLowerCase(Money.TR));}
    private void products(){
        begin("products","Ürünler");
        headerAction("search","Ürün ara",()->{productSearchOpen=!productSearchOpen;products();});
        chips(body,cats(),productCategory,(c)->{productCategory=c;products();});
        LinearLayout list=column();if(productSearchOpen)search(body,"Ürün ara...",q->renderProducts(list,q));add(body,list);renderProducts(list,"");
        floatingAdd("Yeni Ürün",()->productEdit(null));
    }
    private void renderProducts(LinearLayout list,String q){
        list.removeAllViews();for(Product p:data.products){
            if(!("Tümü".equals(productCategory)||p.category.equals(productCategory))||!matches(p.name+" "+p.category,q))continue;
            LinearLayout b=row();card(b);pad(b,8,8);b.setMinimumHeight(dp(85));b.addView(productArtwork(p.category,false),new LinearLayout.LayoutParams(dp(69),dp(68)));gap(b,10);
            LinearLayout c=column();add(c,text(p.name,16,TEXT,true));gap(c,5);TextView price=text("Alış: "+Money.format(p.cost)+"    Satış: "+Money.format(p.price),14,TEXT,false);add(c,price);gap(c,3);add(c,text("Kâr: "+Money.markup(p.cost,p.price),14,GREEN,true));weight(b,c);
            b.addView(square("more","Ürün işlemleri",()->productMenu(p)),new LinearLayout.LayoutParams(dp(24),dp(42)));click(b,()->productEdit(p));add(list,b);gap(list,10);
        }
        if(list.getChildCount()==0){
            add(list,empty(data.products.isEmpty()?"Henüz ürün eklenmedi.":"Bu filtrede ürün bulunamadı.",data.products.isEmpty()?"Örnek ürünleri yükle":null,data.products.isEmpty()?()->loadExampleCatalog(this::products):null));
        }
    }
    private View productArtwork(String category,boolean wizard){
        String key="Kamera".equals(category)?"camera":"Kayıt Cihazı".equals(category)?"xvr":"Disk".equals(category)?"disk":"Aksesuar".equals(category)?"cable":null;
        if(key==null)return new Glyph("edit",BLUE);
        String asset=(wizard&&!"cable".equals(key)?"wizard_":"product_")+key;
        return artwork(asset);
    }
    private void productMenu(Product p){new AlertDialog.Builder(a).setTitle(p.name).setItems(new String[]{"Düzenle","Sil"},(d,i)->{if(i==0)productEdit(p);else confirm("Ürün silinsin mi?","Önceden kaydedilmiş teklifler değişmez.",()->{data.products.remove(p);if(saved())products();});}).show();}
    private void productEdit(Product p){
        begin("productEdit",p==null?"Yeni Ürün":"Ürün Düzenle");
        EditText name=field("Ürün adı",p==null?"":p.name,TXT,body);
        add(body,text("Kategori",13,MUTED,true));gap(body,8);Spinner spinner=new Spinner(a);spinner.setBackground(shape(SURFACE_TOP,SURFACE,12,true));pad(spinner,10,8);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,CATEGORIES);spinner.setAdapter(adapter);if(p!=null){int i=Arrays.asList(CATEGORIES).indexOf(p.category);spinner.setSelection(Math.max(0,i));}add(body,spinner);gap(body,14);
        EditText cost=field("Alış fiyatı (₺)",p==null?"0":Money.input(p.cost),DEC,body);
        EditText price=field("Satış fiyatı (₺)",p==null?"":Money.input(p.price),DEC,body);
        footer(button("Kaydet","check",true,()->{
            try{String n=value(name);if(n.isEmpty())throw new IllegalArgumentException("Ürün adı gerekli.");long c=Money.parse(value(cost)),s=Money.parse(value(price));Product x=p==null?new Product():p;x.name=n;x.category=(String)spinner.getSelectedItem();x.cost=c;x.price=s;if(p==null)data.products.add(x);hideKeyboard();if(saved())products();}catch(RuntimeException ex){toast(ex.getMessage()==null?"Fiyatları kontrol edin.":ex.getMessage());}
        }));
    }
    private void customers(){
        begin("customers","Müşteriler");LinearLayout list=column();search(body,"Müşteri ara...",q->renderCustomers(list,q));add(body,list);renderCustomers(list,"");
        footer(button("Yeni Müşteri","plus",true,()->customerEdit(null)));
    }
    private void renderCustomers(LinearLayout list,String query){
        list.removeAllViews();for(Customer c:data.customers){if(!matches(c.name+" "+c.phone,query))continue;
            LinearLayout b=row();card(b);b.addView(new Glyph("user",BLUE),new LinearLayout.LayoutParams(dp(38),dp(38)));gap(b,12);LinearLayout x=column();add(x,text(c.name,16,TEXT,true));gap(x,6);add(x,text(c.phone.isEmpty()?"Telefon eklenmedi":c.phone,13,MUTED,false));weight(b,x);b.addView(square("more","Müşteri işlemleri",()->new AlertDialog.Builder(a).setTitle(c.name).setItems(new String[]{"Düzenle","Sil"},(d,i)->{if(i==0)customerEdit(c);else confirm("Müşteri silinsin mi?","Eski teklifler korunur.",()->{data.customers.remove(c);if(saved())customers();});}).show()),new LinearLayout.LayoutParams(dp(40),dp(40)));click(b,()->customerEdit(c));add(list,b);gap(list,10);}
        if(list.getChildCount()==0)add(list,empty(data.customers.isEmpty()?"Henüz müşteri eklenmedi.":"Müşteri bulunamadı.",null,null));
    }
    private void customerEdit(Customer c){
        begin("customerEdit",c==null?"Yeni Müşteri":"Müşteri Düzenle");EditText name=field("Ad / Firma",c==null?"":c.name,TXT,body),phone=field("Telefon",c==null?"":c.phone,PHONE,body),address=field("Adres",c==null?"":c.address,MULTI,body);
        footer(button("Kaydet","check",true,()->{if(value(name).isEmpty()){toast("Müşteri adı gerekli.");return;}Customer x=c==null?new Customer():c;x.name=value(name);x.phone=value(phone);x.address=value(address);if(c==null)data.customers.add(x);hideKeyboard();if(saved())customers();}));
    }
    private void newQuote(Quote original){editing=original!=null;selected=original;draft=original==null?new Quote():original.copy();step=0;wizardCategory="Tümü";wizard();}
    private void wizard(){
        begin("wizard",editing?"Teklif Düzenle":"Yeni Teklif");steps();gap(body,14);
        switch(step){case 0:wizardCustomer();break;case 1:wizardProducts();break;case 2:wizardDetail();break;default:wizardSummary();}
    }
    private void steps(){
        View v=new View(a){
            @Override protected void onDraw(Canvas c){float w=getWidth(),unit=w/342f;float cy=17*unit;Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStrokeWidth(2*unit);String[] names={"Müşteri","Ürünler","Detay","Özet"};
                for(int i=0;i<3;i++){float x=w*(i+.5f)/4f;float next=w*(i+1.5f)/4f;p.setColor(i<step?0xff174f89:BORDER);c.drawLine(x+17*unit,cy,next-17*unit,cy,p);}
                for(int i=0;i<4;i++){float x=w*(i+.5f)/4f,r=16.5f*unit;p.setShader(new LinearGradient(x,cy-r,x,cy+r,i==step?BLUE:0xff385068,i==step?BLUE_DARK:0xff203143,Shader.TileMode.CLAMP));c.drawCircle(x,cy,r,p);p.setShader(null);pdfText(c,String.valueOf(i+1),x,cy+5*unit,16*unit,WHITE,true,Paint.Align.CENTER);pdfText(c,names[i],x,cy+38*unit,15*unit,i==step?TEXT:MUTED,i==step,Paint.Align.CENTER);}
            }
        };v.setContentDescription("Adım "+(step+1)+"/4: "+new String[]{"Müşteri","Ürünler","Detay","Özet"}[step]);body.addView(v,new LinearLayout.LayoutParams(-1,dp(66)));line(body);
    }
    private void wizardCustomer(){
        if(!data.customers.isEmpty()){add(body,button("Kayıtlı Müşteri Seç","users",false,()->{String[] names=new String[data.customers.size()];for(int i=0;i<names.length;i++)names[i]=data.customers.get(i).name;new AlertDialog.Builder(a).setTitle("Müşteri seç").setItems(names,(d,i)->{Customer c=data.customers.get(i);wizardName.setText(c.name);wizardPhone.setText(c.phone);wizardAddress.setText(c.address);}).show();}));gap(body,14);}
        wizardName=field("Müşteri / Firma",draft.customer,TXT,body);wizardPhone=field("Telefon",draft.phone,PHONE,body);wizardAddress=field("Adres",draft.address,MULTI,body);
        footer(button("Devam Et","next",true,this::advance));
    }
    private void wizardProducts(){
        LinearLayout list=column();search(body,"Ürün ara...",q->renderWizardProducts(list,q));chips(body,cats(),wizardCategory,c->{wizardCategory=c;wizard();});add(body,list);renderWizardProducts(list,"");
        LinearLayout foot=row();foot.setBackground(shape(0xff0c2135,0xff071827,15,true));pad(foot,14,9);LinearLayout total=column();add(total,text("Ara Toplam:",14,TEXT,true));gap(total,2);TextView amount=text(Money.format(draft.subtotal()),19,TEXT,true);add(total,amount);weight(foot,total);gap(foot,8);foot.addView(button("Devam Et","next",true,this::advance),new LinearLayout.LayoutParams(dp(143),dp(46)));footer(foot);wizardAmount=amount;
    }
    private TextView wizardAmount;
    private Line draftLine(String id){for(Line l:draft.lines)if(l.productId.equals(id))return l;return null;}
    private void renderWizardProducts(LinearLayout list,String query){
        list.removeAllViews();
        // Existing quote snapshots stay selectable even if catalog items were deleted.
        List<Product> catalog=new ArrayList<>(data.products);
        for(Line snap:draft.lines){boolean found=false;for(Product p:catalog)if(p.id.equals(snap.productId)){found=true;break;}if(!found){Product p=new Product();p.id=snap.productId;p.name=snap.name;p.category=snap.category;p.price=snap.price;p.cost=snap.cost;catalog.add(p);}}
        for(Product p:catalog){if(!("Tümü".equals(wizardCategory)||p.category.equals(wizardCategory))||!matches(p.name,query))continue;
            LinearLayout b=row();card(b);pad(b,8,8);b.setMinimumHeight(dp(78));b.addView(productArtwork(p.category,true),new LinearLayout.LayoutParams(dp(65),dp(62)));gap(b,8);
            LinearLayout c=column();Line existing=draftLine(p.id);add(c,text(existing==null?p.name:existing.name,15,TEXT,true));gap(c,4);add(c,text(Money.format(existing==null?p.price:existing.price),16,TEXT,true));weight(b,c);gap(b,5);
            LinearLayout qty=row();TextView count=text(String.valueOf(existing==null?0:existing.qty),16,TEXT,true);count.setGravity(Gravity.CENTER);
            View minus=quantityButton("−",false,()->changeQty(p,-1,count));View plus=quantityButton("+",true,()->changeQty(p,1,count));qty.addView(minus,new LinearLayout.LayoutParams(dp(30),dp(32)));qty.addView(count,new LinearLayout.LayoutParams(dp(30),-2));qty.addView(plus,new LinearLayout.LayoutParams(dp(30),dp(32)));b.addView(qty);add(list,b);gap(list,10);
        }
        if(list.getChildCount()==0)add(list,empty(data.products.isEmpty()?"Önce Ürünler bölümünden fiyat listenizi oluşturun.":"Ürün bulunamadı.",null,null));
        gap(list,4);add(list,button("Özel Ürün / Hizmet Ekle","plus",false,()->customLine(list)));
    }
    private void customLine(LinearLayout list){
        LinearLayout form=paddedColumn();GradientDrawable bg=shape(BG,BG,0,false);form.setBackground(bg);EditText n=field("Ürün / Hizmet","",TXT,form),p=field("Birim fiyat (₺)","",DEC,form),c=field("Maliyet (₺)","0",DEC,form);
        AlertDialog d=new AlertDialog.Builder(a).setTitle("Özel Kalem").setView(form).setNegativeButton("Vazgeç",null).setPositiveButton("Ekle",null).create();d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{if(value(n).isEmpty())throw new IllegalArgumentException("Ad gerekli.");Product product=new Product();product.name=value(n);product.category="İşçilik";product.price=Money.parse(value(p));product.cost=Money.parse(value(c));draft.lines.add(Line.from(product));d.dismiss();renderWizardProducts(list,"");refreshWizardAmount();}catch(RuntimeException ex){toast("Ad ve fiyatları kontrol edin.");}}));d.show();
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
        if(!collectStep(true))return;LinearLayout form=paddedColumn();EditText qty=field("Adet",String.valueOf(l.qty),NUM,form),price=field("Birim fiyat",Money.input(l.price),DEC,form);
        AlertDialog d=new AlertDialog.Builder(a).setTitle(l.name).setView(form).setNegativeButton("Vazgeç",null).setPositiveButton("Kaydet",null).create();d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{int amount=Integer.parseInt(value(qty));if(amount<1||amount>Money.MAX_QTY)throw new IllegalArgumentException();long p=Money.parse(value(price));l.qty=amount;l.price=p;d.dismiss();wizard();}catch(RuntimeException ex){toast("Adet veya fiyat geçersiz.");}}));d.show();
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
        headerAction("more","Teklif işlemleri",()->new AlertDialog.Builder(a).setTitle(q.number).setItems(new String[]{"Teklif bilgileri","Tahmini kâr (özel)","Teklifi sil"},(d,i)->{if(i==0)new AlertDialog.Builder(a).setTitle("Teklif Bilgileri").setMessage("Geçerlilik: "+q.validity+" gün"+(q.address.isEmpty()?"":"\nAdres: "+q.address)+(q.notes.isEmpty()?"":"\nNot: "+q.notes)).setPositiveButton("Kapat",null).show();else if(i==1)new AlertDialog.Builder(a).setTitle("Tahmini Kâr").setMessage(Money.format(q.profit())).setPositiveButton("Kapat",null).show();else confirm("Teklif silinsin mi?","Bu işlem geri alınamaz.",()->{data.quotes.remove(q);if(saved())quotes();});}).show());
        LinearLayout b=row();card(b);b.setMinimumHeight(dp(56));weight(b,text(q.number,25,TEXT,true));View status=badge(q.status,statusColor(q.status));click(status,()->new AlertDialog.Builder(a).setTitle("Teklif durumu").setItems(new String[]{"Bekliyor","Onaylandı","Reddedildi"},(d,i)->{q.status=new String[]{"Bekliyor","Onaylandı","Reddedildi"}[i];if(saved())detail(q);}).show());b.addView(status);add(body,b);gap(body,12);
        quoteInfo(q,true);gap(body,17);LinearLayout r=row();weight(r,tile("file","PDF",()->pdf(q)));gap(r,12);weight(r,tile("share","Paylaş",()->share(q)));gap(r,12);weight(r,tile("edit","Düzenle",()->newQuote(q)));add(body,r);
    }
    private void tablePair(LinearLayout target,String label,String value,boolean bold,int valueColor,int height){
        LinearLayout r=row();pad(r,14,4);r.setMinimumHeight(dp(height));TextView l=text(label,14,TEXT,bold);weight(r,l);gap(r,7);TextView amount=text(value,14,valueColor,bold);amount.setGravity(Gravity.END);r.addView(amount);add(target,r);
    }
    private void quoteInfo(Quote q,boolean detailView){
        LinearLayout customer=row();pad(customer,12,2);customer.setMinimumHeight(dp(49));LinearLayout avatar=row();avatar.setGravity(Gravity.CENTER);avatar.setBackground(shape(0xff0b263b,0xff081c2e,30,false));avatar.addView(artwork("detail_avatar"),new LinearLayout.LayoutParams(dp(42),dp(42)));customer.addView(avatar,new LinearLayout.LayoutParams(dp(42),dp(42)));gap(customer,12);
        LinearLayout info=column();add(info,text(q.customer,17,TEXT,true));gap(info,4);if(!q.phone.isEmpty())add(info,text(q.phone,15,MUTED,false));if(!detailView&&!q.address.isEmpty())add(info,text(q.address,13,MUTED,false));weight(customer,info);add(body,customer);gap(body,10);
        LinearLayout table=column();table.setBackground(shape(0xff0d1824,0xff070f19,13,true));table.setClipToOutline(true);
        LinearLayout header=column();header.setBackgroundColor(0xff0f1c29);tablePair(header,"Ürün / Hizmet","Tutar",true,TEXT,35);add(table,header);
        for(Line l:q.lines){tablePair(table,l.name+" ("+l.qty+" adet)",Money.format(l.amount()),false,TEXT,28);line(table);}add(body,table);gap(body,10);
        LinearLayout totals=column();totals.setBackground(shape(0xff101d2a,0xff0a1521,13,true));totals.setClipToOutline(true);gap(totals,5);
        tablePair(totals,"Ara Toplam",Money.format(q.subtotal()),true,TEXT,26);tablePair(totals,"İndirim","−"+Money.format(q.discount),true,GREEN,26);tablePair(totals,"KDV (%"+q.vat+")",Money.format(q.tax()),false,TEXT,26);gap(totals,6);line(totals);
        LinearLayout r=row();r.setBackground(shape(0xff0b3057,0xff08223e,0,false));pad(r,14,12);r.setMinimumHeight(dp(50));weight(r,text("Genel Toplam",20,TEXT,true));r.addView(text(Money.format(q.total()),23,0xff70c0ff,true));add(totals,r);add(body,totals);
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
        chart.addView(new Trend(trend,labels),new LinearLayout.LayoutParams(-1,dp(170)));add(body,chart);gap(body,12);
        LinearLayout top=column();card(top);LinearLayout best=row();best.addView(artwork("report_trophy"),new LinearLayout.LayoutParams(dp(24),dp(24)));gap(best,9);best.addView(text("En Çok Satılan Ürünler",17,TEXT,true));add(top,best);gap(top,12);
        List<Map.Entry<String,Integer>> ranking=new ArrayList<>(sold.entrySet());ranking.sort((x,y)->Integer.compare(y.getValue(),x.getValue()));if(ranking.isEmpty())add(top,text("Seçilen dönemde onaylanan teklif yok.",13,MUTED,false));
        for(int i=0;i<Math.min(8,ranking.size());i++){Map.Entry<String,Integer> item=ranking.get(i);pair(top,item.getKey(),item.getValue()+" adet",TEXT,false);if(i<ranking.size()-1){line(top);gap(top,8);}}
        add(body,top);
    }
    private void selectReportPeriod(){
        new AlertDialog.Builder(a).setTitle("Rapor dönemi").setItems(new String[]{"Tüm zamanlar","Tarih aralığı seç"},(d,i)->{if(i==0){reportRange="Özel";reportFrom=0;reportUntil=Long.MAX_VALUE;reports();return;}Calendar now=Calendar.getInstance();new android.app.DatePickerDialog(a,(p,y,m,day)->{Calendar from=Calendar.getInstance();from.clear();from.set(y,m,day);new android.app.DatePickerDialog(a,(p2,y2,m2,d2)->{Calendar until=Calendar.getInstance();until.clear();until.set(y2,m2,d2);until.add(Calendar.DATE,1);if(until.getTimeInMillis()<=from.getTimeInMillis()){toast("Bitiş tarihi başlangıçtan önce olamaz.");return;}reportFrom=from.getTimeInMillis();reportUntil=until.getTimeInMillis();reportRange="Özel";reports();},now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show();},now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show();}).show();
    }
    private void settings(){
        begin("settings","Ayarlar");section("Firma Bilgileri");
        EditText phone=field("Telefon",data.phone,PHONE,body),email=field("E-posta",data.email,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,body),address=field("Adres",data.address,MULTI,body);
        add(body,button("Firma Bilgilerini Kaydet","check",true,()->{data.phone=value(phone);data.email=value(email);data.address=value(address);hideKeyboard();if(saved())toast("Firma bilgileri kaydedildi.");}));gap(body,20);section("Ürün Kataloğu");
        add(body,text("Tasarımı denemek için düzenlenebilir örnek ürünler ekleyebilirsin. Fiyatlar piyasa verisi değildir.",13,MUTED,false));gap(body,10);
        add(body,button("Örnek Ürünleri Ekle","box",false,()->loadExampleCatalog(()->toast("Örnek katalog hazır."))));
    }
    private void loadExampleCatalog(Runnable after){
        confirm("Örnek ürünler eklensin mi?","Örnek fiyatlar gerçek piyasa fiyatı değildir.",()->{example("Dahua 5 MP Bullet Kamera","Kamera",110000,150000);example("Dahua 8 Kanal XVR","Kayıt Cihazı",240000,320000);example("1 TB Güvenlik Diski","Disk",130000,180000);example("Cat6 UTP Kablo (305 m)","Aksesuar",220000,280000);example("Montaj ve İşçilik","İşçilik",0,200000);if(saved())after.run();});
    }
    private void example(String n,String c,long cost,long price){for(Product p:data.products)if(p.name.equals(n))return;Product p=new Product();p.name=n;p.category=c;p.cost=cost;p.price=price;data.products.add(p);}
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
    private void pdfBrand(Canvas c,float x,float y,float w,float h){if(!drawArtwork(c,"pdf_brand",x,y,w,h))throw new IllegalStateException("PDF marka görseli eksik.");}
    private void pdfWaves(Canvas c,float top,float width,float height,boolean bottom){if(bottom)drawArtwork(c,"pdf_wave_bottom",0,top,width,height);else drawArtwork(c,"pdf_wave_top",width*.38f,top,width*.62f,height);}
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
            case "check":c.drawCircle(12,12,10,p);path.moveTo(7,12);path.lineTo(10,16);path.lineTo(17,8);c.drawPath(path,p);break;
            case "clock":c.drawCircle(12,12,10,p);c.drawLine(12,5,12,12,p);c.drawLine(12,12,17,14,p);break;
            case "coins":for(int i=0;i<3;i++)c.drawOval(3,3+i*6,21,11+i*6,p);break;
            case "file":path.moveTo(5,2);path.lineTo(14,2);path.lineTo(20,8);path.lineTo(20,22);path.lineTo(5,22);path.close();path.moveTo(14,2);path.lineTo(14,8);path.lineTo(20,8);c.drawPath(path,p);c.drawLine(8,12,17,12,p);c.drawLine(8,16,17,16,p);break;
            case "box":path.moveTo(12,2);path.lineTo(22,8);path.lineTo(22,17);path.lineTo(12,22);path.lineTo(2,17);path.lineTo(2,8);path.close();path.moveTo(2,8);path.lineTo(12,14);path.lineTo(22,8);path.moveTo(12,14);path.lineTo(12,22);c.drawPath(path,p);break;
            case "user":case "users":c.drawCircle(11,7,4,p);c.drawRoundRect(3,14,19,22,5,5,p);if("users".equals(type)){c.drawArc(13,3,23,11,-60,140,false,p);c.drawArc(15,13,24,22,-80,130,false,p);}break;
            case "chart":p.setStyle(Paint.Style.FILL);c.drawRoundRect(3,14,7,22,1,1,p);c.drawRoundRect(10,8,14,22,1,1,p);c.drawRoundRect(17,2,21,22,1,1,p);break;
            case "share":c.drawLine(7,12,17,5,p);c.drawLine(7,12,17,19,p);c.drawCircle(5,12,3,p);c.drawCircle(19,4,3,p);c.drawCircle(19,20,3,p);break;
            case "edit":c.drawRoundRect(3,5,19,21,2,2,p);path.moveTo(8,16);path.lineTo(9,12);path.lineTo(19,2);path.lineTo(22,5);path.lineTo(12,15);path.close();c.drawPath(path,p);break;
            case "more":p.setStyle(Paint.Style.FILL);for(int i=0;i<3;i++)c.drawCircle(12,5+7*i,1.8f,p);break;
            case "search":c.drawCircle(10,10,6.5f,p);c.drawLine(15,15,21,21,p);break;
            default:c.drawCircle(12,12,9,p);
        }c.restore();
    }
}
