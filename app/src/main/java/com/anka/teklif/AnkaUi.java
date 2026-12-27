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
    static final int SURFACE=0xff0d1926, SURFACE_TOP=0xff122234,
        BORDER=0xff203449, BLUE_DARK=0xff0054db,
        TEXT=0xfff5f7fc, MUTED=0xffaabbd0, GREEN=0xff29e88b, PURPLE=0xffbe84fb,
        GOLD=0xffffca49, NAVY=0xff08316a, WHITE=0xffffffff, PAPER=0xfff7faff;
    static final int RADIUS=16, SPACE=14;
    static final String FONT="sans-serif";
    private final Activity a; private final Store data;
    private LinearLayout root, body;
    private String screen="home", productCategory="Tümü", wizardCategory="Tümü", quoteFilter="Tümü", reportRange="Bu Ay";
    private int step=0;
    private Quote draft,selected;
    private EditText wizardName,wizardPhone,wizardAddress,wizardDiscount,wizardVat,wizardValidity,wizardNotes;
    private boolean editing=false;
    AnkaUi(Activity a, Store data){this.a=a;this.data=data;this.BG=a.getColor(R.color.anka_background);this.BLUE=a.getColor(R.color.anka_accent);}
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
    private int dp(float v){return Math.round(v*a.getResources().getDisplayMetrics().density);}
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
        TextView t=new TextView(a);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setFontFeatureSettings("tnum");
        t.setTypeface(Typeface.create(FONT,bold?Typeface.BOLD:Typeface.NORMAL));t.setIncludeFontPadding(false);t.setLineSpacing(dp(2),1);return t;
    }
    private TextView title(String value){return text(value,21,TEXT,true);}
    private void add(LinearLayout parent,View child){parent.addView(child,new LinearLayout.LayoutParams(-1,-2));}
    private void gap(LinearLayout parent,int value){View v=new View(a);parent.addView(v,new LinearLayout.LayoutParams(parent.getOrientation()==LinearLayout.HORIZONTAL?dp(value):1,parent.getOrientation()==LinearLayout.VERTICAL?dp(value):1));}
    private void line(LinearLayout parent){View v=new View(a);v.setBackgroundColor(BORDER);parent.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void weight(LinearLayout row,View child){row.addView(child,new LinearLayout.LayoutParams(0,-2,1));}
    private void click(View v,Runnable run){v.setOnClickListener(x->run.run());v.setClickable(true);v.setFocusable(true);}
    private void pad(View v,int h,int vert){v.setPadding(dp(h),dp(vert),dp(h),dp(vert));}
    private View button(String label,String icon,boolean primary,Runnable action){
        LinearLayout box=row();box.setGravity(Gravity.CENTER);ripple(box,primary,14);pad(box,14,15);
        if(icon!=null){box.addView(new Glyph(icon,primary?WHITE:BLUE),new LinearLayout.LayoutParams(dp(22),dp(22)));gap(box,9);}
        TextView t=text(label,15,TEXT,true);t.setGravity(Gravity.CENTER);box.addView(t,new LinearLayout.LayoutParams(-2,-2));click(box,action);box.setContentDescription(label);return box;
    }
    private View square(String icon,String desc,Runnable action){
        LinearLayout b=row();b.setGravity(Gravity.CENTER);ripple(b,false,12);b.addView(new Glyph(icon,TEXT),new LinearLayout.LayoutParams(dp(23),dp(23)));b.setContentDescription(desc);click(b,action);return b;
    }
    private void begin(String key,String header){
        screen=key;root=column();root.setBackgroundColor(BG);root.setFitsSystemWindows(false);
        a.setContentView(root);
        if(header!=null){LinearLayout h=row();pad(h,14,12);h.addView(square("back","Geri",()->back()),new LinearLayout.LayoutParams(dp(42),dp(42)));gap(h,13);weight(h,title(header));add(root,h);}
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        body=column();body.setPadding(dp(SPACE),dp(8),dp(SPACE),dp(18));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void footer(View v){LinearLayout f=paddedColumn();f.setBackgroundColor(BG);add(f,v);add(root,f);}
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
        EditText e=new EditText(a);e.setText(initial);e.setHint(hint);e.setTextSize(15);e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTypeface(Typeface.create(FONT,Typeface.NORMAL));
        e.setInputType(type);e.setSingleLine((type&InputType.TYPE_TEXT_FLAG_MULTI_LINE)==0);e.setBackground(shape(SURFACE_TOP,SURFACE,12,true));pad(e,14,13);e.setSelectAllOnFocus(false);return e;
    }
    private String value(EditText e){return e.getText().toString().trim();}
    private static final int TXT=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, NUM=InputType.TYPE_CLASS_NUMBER, DEC=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL, PHONE=InputType.TYPE_CLASS_PHONE, MULTI=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    private void pair(LinearLayout parent,String label,String val,int color,boolean bold){
        LinearLayout r=row();TextView l=text(label,14,TEXT,bold);weight(r,l);TextView t=text(val,14,color,bold);t.setGravity(Gravity.END);r.addView(t);add(parent,r);gap(parent,9);
    }
    private View badge(String s,int color){TextView t=text(s,12,color,true);t.setBackground(shape(0xff12352c,0xff103128,20,false));pad(t,10,6);return t;}
    private void home(){
        begin("home",null);
        LinearLayout hero=column();hero.setBackground(shape(BG,0xff071b33,18,false));
        LinearLayout h=row();h.addView(square("menu","Ayarlar",this::settings),new LinearLayout.LayoutParams(dp(42),dp(42)));View space=new View(a);weight(h,space);h.addView(square("bell","Bekleyen teklifler",()->{quoteFilter="Bekliyor";quotes();}),new LinearLayout.LayoutParams(dp(42),dp(42)));add(hero,h);
        Brand brand=new Brand(false);add(hero,brand);hero.addView(new Waves(false),new LinearLayout.LayoutParams(-1,dp(38)));add(body,hero);gap(body,12);
        int approved=0,pending=0;long revenue=0;
        for(Quote q:data.quotes){if("Onaylandı".equals(q.status)){approved++;revenue+=Money.net(q.subtotal(),q.discount);}else if("Bekliyor".equals(q.status))pending++;}
        LinearLayout r=row();weight(r,stat("file","Toplam Teklif",String.valueOf(data.quotes.size()),BLUE));gap(r,12);weight(r,stat("check","Onaylanan",String.valueOf(approved),GREEN));add(body,r);gap(body,12);
        r=row();weight(r,stat("clock","Bekleyen",String.valueOf(pending),PURPLE));gap(r,12);weight(r,stat("coins","Toplam Ciro",Money.format(revenue),GOLD));add(body,r);gap(body,18);
        add(body,button("Yeni Teklif Oluştur","plus",true,()->newQuote(null)));gap(body,18);
        r=row();weight(r,tile("box","Ürünler",this::products));gap(r,12);weight(r,tile("users","Müşteriler",this::customers));add(body,r);gap(body,12);
        r=row();weight(r,tile("file","Teklifler",()->{quoteFilter="Tümü";quotes();}));gap(r,12);weight(r,tile("chart","Raporlar",this::reports));add(body,r);
    }
    private View stat(String icon,String caption,String value,int color){
        LinearLayout b=row();card(b);b.addView(new Glyph(icon,color),new LinearLayout.LayoutParams(dp(32),dp(32)));gap(b,10);
        LinearLayout c=column();add(c,text(caption,12,MUTED,false));gap(c,5);TextView v=text(value,19,TEXT,true);v.setMaxLines(2);add(c,v);weight(b,c);return b;
    }
    private View tile(String icon,String label,Runnable action){
        LinearLayout b=column();b.setGravity(Gravity.CENTER);ripple(b,false,RADIUS);pad(b,10,15);
        b.addView(new Glyph(icon,BLUE),new LinearLayout.LayoutParams(dp(32),dp(32)));gap(b,8);TextView t=text(label,15,TEXT,true);t.setGravity(Gravity.CENTER);add(b,t);click(b,action);return b;
    }
    private void chips(LinearLayout target,String[] options,String active,java.util.function.Consumer<String> on){
        HorizontalScrollView s=new HorizontalScrollView(a);s.setHorizontalScrollBarEnabled(false);
        LinearLayout r=row();for(String option:options){TextView t=text(option,13,TEXT,true);pad(t,15,11);ripple(t,option.equals(active),18);click(t,()->on.accept(option));r.addView(t);gap(r,7);}s.addView(r);add(target,s);gap(target,12);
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
        chips(body,cats(),productCategory,(c)->{productCategory=c;products();});
        LinearLayout list=column();search(body,"Ürün ara...",q->renderProducts(list,q));add(body,list);renderProducts(list,"");
        footer(button("Yeni Ürün","plus",true,()->productEdit(null)));
    }
    private void renderProducts(LinearLayout list,String q){
        list.removeAllViews();for(Product p:data.products){
            if(!("Tümü".equals(productCategory)||p.category.equals(productCategory))||!matches(p.name+" "+p.category,q))continue;
            LinearLayout b=row();card(b);b.addView(new ProductArt(p.category),new LinearLayout.LayoutParams(dp(66),dp(62)));gap(b,12);
            LinearLayout c=column();add(c,text(p.name,15,TEXT,true));gap(c,6);add(c,text("Alış: "+Money.format(p.cost)+"   Satış: "+Money.format(p.price),12,MUTED,false));add(c,text("Kâr: "+Money.markup(p.cost,p.price),13,GREEN,true));weight(b,c);
            b.addView(square("more","Ürün işlemleri",()->productMenu(p)),new LinearLayout.LayoutParams(dp(38),dp(44)));click(b,()->productEdit(p));add(list,b);gap(list,10);
        }
        if(list.getChildCount()==0)add(list,empty(data.products.isEmpty()?"Henüz ürün eklenmedi.":"Bu filtrede ürün bulunamadı.",null,null));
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
        LinearLayout r=row();String[] labels={"Müşteri","Ürünler","Detay","Özet"};
        for(int i=0;i<4;i++){LinearLayout v=column();v.setGravity(Gravity.CENTER);TextView n=text(String.valueOf(i+1),15,WHITE,true);n.setGravity(Gravity.CENTER);n.setBackground(shape(i==step?BLUE:i<step?0xff1c5c99:0xff25384b,i==step?BLUE_DARK:0xff24384b,25,false));v.addView(n,new LinearLayout.LayoutParams(dp(35),dp(35)));gap(v,7);TextView l=text(labels[i],12,i==step?TEXT:MUTED,i==step);l.setGravity(Gravity.CENTER);add(v,l);weight(r,v);if(i<3){View bar=new View(a);bar.setBackgroundColor(i<step?BLUE:BORDER);r.addView(bar,new LinearLayout.LayoutParams(dp(13),dp(2)));}}
        add(body,r);
    }
    private void wizardCustomer(){
        if(!data.customers.isEmpty()){add(body,button("Kayıtlı Müşteri Seç","users",false,()->{String[] names=new String[data.customers.size()];for(int i=0;i<names.length;i++)names[i]=data.customers.get(i).name;new AlertDialog.Builder(a).setTitle("Müşteri seç").setItems(names,(d,i)->{Customer c=data.customers.get(i);wizardName.setText(c.name);wizardPhone.setText(c.phone);wizardAddress.setText(c.address);}).show();}));gap(body,14);}
        wizardName=field("Müşteri / Firma",draft.customer,TXT,body);wizardPhone=field("Telefon",draft.phone,PHONE,body);wizardAddress=field("Adres",draft.address,MULTI,body);
        footer(button("Devam Et","next",true,this::advance));
    }
    private void wizardProducts(){
        LinearLayout list=column();search(body,"Ürün ara...",q->renderWizardProducts(list,q));chips(body,cats(),wizardCategory,c->{wizardCategory=c;wizard();});add(body,list);renderWizardProducts(list,"");
        LinearLayout foot=row();LinearLayout total=column();add(total,text("Ara Toplam:",13,MUTED,true));gap(total,4);TextView amount=text(Money.format(draft.subtotal()),19,TEXT,true);add(total,amount);weight(foot,total);gap(foot,10);foot.addView(button("Devam Et","next",true,this::advance));footer(foot);wizardAmount=amount;
    }
    private TextView wizardAmount;
    private Line draftLine(String id){for(Line l:draft.lines)if(l.productId.equals(id))return l;return null;}
    private void renderWizardProducts(LinearLayout list,String query){
        list.removeAllViews();
        // Existing quote snapshots stay selectable even if catalog items were deleted.
        List<Product> catalog=new ArrayList<>(data.products);
        for(Line snap:draft.lines){boolean found=false;for(Product p:catalog)if(p.id.equals(snap.productId)){found=true;break;}if(!found){Product p=new Product();p.id=snap.productId;p.name=snap.name;p.category=snap.category;p.price=snap.price;p.cost=snap.cost;catalog.add(p);}}
        for(Product p:catalog){if(!("Tümü".equals(wizardCategory)||p.category.equals(wizardCategory))||!matches(p.name,query))continue;
            LinearLayout b=row();card(b);b.addView(new ProductArt(p.category),new LinearLayout.LayoutParams(dp(54),dp(54)));gap(b,10);
            LinearLayout c=column();Line existing=draftLine(p.id);add(c,text(existing==null?p.name:existing.name,14,TEXT,true));gap(c,5);add(c,text(Money.format(existing==null?p.price:existing.price),15,TEXT,true));weight(b,c);gap(b,5);
            LinearLayout qty=row();TextView count=text(String.valueOf(existing==null?0:existing.qty),16,TEXT,true);count.setGravity(Gravity.CENTER);
            View minus=quantityButton("−",false,()->changeQty(p,-1,count));View plus=quantityButton("+",true,()->changeQty(p,1,count));qty.addView(minus,new LinearLayout.LayoutParams(dp(38),dp(44)));qty.addView(count,new LinearLayout.LayoutParams(dp(31),-2));qty.addView(plus,new LinearLayout.LayoutParams(dp(38),dp(44)));b.addView(qty);add(list,b);gap(list,10);
        }
        if(list.getChildCount()==0)add(list,empty(data.products.isEmpty()?"Önce Ürünler bölümünden fiyat listenizi oluşturun.":"Ürün bulunamadı.",null,null));
        gap(list,4);add(list,button("Özel Ürün / Hizmet Ekle","plus",false,()->customLine(list)));
    }
    private void customLine(LinearLayout list){
        LinearLayout form=paddedColumn();GradientDrawable bg=shape(BG,BG,0,false);form.setBackground(bg);EditText n=field("Ürün / Hizmet","",TXT,form),p=field("Birim fiyat (₺)","",DEC,form),c=field("Maliyet (₺)","0",DEC,form);
        AlertDialog d=new AlertDialog.Builder(a).setTitle("Özel Kalem").setView(form).setNegativeButton("Vazgeç",null).setPositiveButton("Ekle",null).create();d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{if(value(n).isEmpty())throw new IllegalArgumentException("Ad gerekli.");Product product=new Product();product.name=value(n);product.category="İşçilik";product.price=Money.parse(value(p));product.cost=Money.parse(value(c));draft.lines.add(Line.from(product));d.dismiss();renderWizardProducts(list,"");refreshWizardAmount();}catch(RuntimeException ex){toast("Ad ve fiyatları kontrol edin.");}}));d.show();
    }
    private View quantityButton(String label,boolean primary,Runnable action){TextView b=text(label,21,WHITE,true);b.setGravity(Gravity.CENTER);ripple(b,primary,10);b.setContentDescription(primary?"Adedi artır":"Adedi azalt");click(b,action);return b;}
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
        selected=q;begin("detail","Teklif Detayı");LinearLayout b=row();card(b);weight(b,text(q.number,23,TEXT,true));View status=badge(q.status,statusColor(q.status));click(status,()->new AlertDialog.Builder(a).setTitle("Teklif durumu").setItems(new String[]{"Bekliyor","Onaylandı","Reddedildi"},(d,i)->{q.status=new String[]{"Bekliyor","Onaylandı","Reddedildi"}[i];if(saved())detail(q);}).show());b.addView(status);add(body,b);gap(body,12);
        quoteInfo(q,true);gap(body,12);LinearLayout r=row();weight(r,tile("file","PDF",()->pdf(q)));gap(r,10);weight(r,tile("share","Paylaş",()->share(q)));gap(r,10);weight(r,tile("edit","Düzenle",()->newQuote(q)));add(body,r);gap(body,10);add(body,button("Teklif Durumunu Değiştir",null,false,()->status.performClick()));
        gap(body,10);add(body,button("Teklifi Sil",null,false,()->confirm("Teklif silinsin mi?","Bu işlem geri alınamaz.",()->{data.quotes.remove(q);if(saved())quotes();})));
    }
    private void quoteInfo(Quote q,boolean showPrivate){
        LinearLayout c=row();card(c);c.addView(new Glyph("user",BLUE),new LinearLayout.LayoutParams(dp(40),dp(40)));gap(c,10);LinearLayout info=column();add(info,text(q.customer,16,TEXT,true));if(!q.phone.isEmpty())add(info,text(q.phone,13,MUTED,false));if(!q.address.isEmpty())add(info,text(q.address,13,MUTED,false));weight(c,info);add(body,c);gap(body,12);
        LinearLayout table=column();card(table);pair(table,"Ürün / Hizmet","Tutar",TEXT,true);line(table);gap(table,10);for(Line l:q.lines){pair(table,l.name+" ("+l.qty+" adet)",Money.format(l.amount()),TEXT,false);line(table);gap(table,7);}add(body,table);gap(body,12);
        LinearLayout totals=column();card(totals);pair(totals,"Ara Toplam",Money.format(q.subtotal()),TEXT,true);pair(totals,"İndirim","−"+Money.format(q.discount),GREEN,false);pair(totals,"KDV (%"+q.vat+")",Money.format(q.tax()),TEXT,false);line(totals);gap(totals,12);LinearLayout r=row();r.setBackground(shape(0xff0b3764,0xff082847,10,false));pad(r,12,13);weight(r,text("Genel Toplam",16,TEXT,true));r.addView(text(Money.format(q.total()),19,0xff74bcff,true));add(totals,r);add(body,totals);
        gap(body,12);add(body,text("Geçerlilik: "+q.validity+" gün",13,MUTED,false));if(!q.notes.isEmpty()){gap(body,6);add(body,text(q.notes,14,TEXT,false));}if(showPrivate){gap(body,12);LinearLayout p=column();card(p);pair(p,"Tahmini kâr (özel)",Money.format(q.profit()),GREEN,true);add(body,p);}
    }
    private void reports(){
        begin("reports","Raporlar");
        chips(body,new String[]{"Bu Ay","3 Ay","1 Yıl","Tümü"},reportRange,s->{reportRange=s;reports();});
        Calendar start=Calendar.getInstance();start.set(Calendar.DAY_OF_MONTH,1);start.set(Calendar.HOUR_OF_DAY,0);start.set(Calendar.MINUTE,0);start.set(Calendar.SECOND,0);start.set(Calendar.MILLISECOND,0);
        int months="3 Ay".equals(reportRange)?3:"1 Yıl".equals(reportRange)?12:1;
        if("Tümü".equals(reportRange))months=12;
        start.add(Calendar.MONTH,-(months-1));long after="Tümü".equals(reportRange)?0:start.getTimeInMillis();
        long revenue=0,profit=0;Map<String,Integer> sold=new HashMap<>();int approved=0;
        for(Quote q:data.quotes)if("Onaylandı".equals(q.status)&&q.created>=after){approved++;revenue+=Money.net(q.subtotal(),q.discount);profit+=q.profit();for(Line l:q.lines)sold.put(l.name,sold.getOrDefault(l.name,0)+l.qty);}
        LinearLayout r=row();weight(r,stat("coins","Ciro (KDV hariç)",Money.format(revenue),GREEN));gap(r,10);weight(r,stat("chart","Kâr",Money.format(profit),PURPLE));add(body,r);gap(body,12);
        LinearLayout chart=column();card(chart);add(chart,text("Aylık Ciro",17,TEXT,true));gap(chart,10);
        long[] trend=new long[6];String[] labels=new String[6];Calendar cal=Calendar.getInstance();cal.set(Calendar.DAY_OF_MONTH,1);cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);cal.add(Calendar.MONTH,-5);
        for(int i=0;i<6;i++){long first=cal.getTimeInMillis();labels[i]=new SimpleDateFormat("MMM",Money.TR).format(cal.getTime());cal.add(Calendar.MONTH,1);long last=cal.getTimeInMillis();for(Quote q:data.quotes)if("Onaylandı".equals(q.status)&&q.created>=first&&q.created<last)trend[i]+=Money.net(q.subtotal(),q.discount);}
        chart.addView(new Trend(trend,labels),new LinearLayout.LayoutParams(-1,dp(190)));add(body,chart);gap(body,12);
        LinearLayout top=column();card(top);add(top,text("En Çok Satılan Ürünler",17,TEXT,true));gap(top,12);
        List<Map.Entry<String,Integer>> ranking=new ArrayList<>(sold.entrySet());ranking.sort((x,y)->Integer.compare(y.getValue(),x.getValue()));if(ranking.isEmpty())add(top,text("Seçilen dönemde onaylanan teklif yok.",13,MUTED,false));
        for(int i=0;i<Math.min(8,ranking.size());i++){Map.Entry<String,Integer> item=ranking.get(i);pair(top,item.getKey(),item.getValue()+" adet",TEXT,false);if(i<ranking.size()-1){line(top);gap(top,8);}}
        add(body,top);gap(body,12);add(body,text("Onaylanan teklif: "+approved+" • Ciro ve kâr, KDV hariçtir.",12,MUTED,false));
    }
    private void settings(){
        begin("settings","Ayarlar");section("Firma Bilgileri");
        EditText phone=field("Telefon",data.phone,PHONE,body),email=field("E-posta",data.email,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,body),address=field("Adres",data.address,MULTI,body);
        add(body,button("Firma Bilgilerini Kaydet","check",true,()->{data.phone=value(phone);data.email=value(email);data.address=value(address);hideKeyboard();if(saved())toast("Firma bilgileri kaydedildi.");}));gap(body,20);section("Ürün Kataloğu");
        add(body,text("Tasarımı denemek için düzenlenebilir örnek ürünler ekleyebilirsin. Fiyatlar piyasa verisi değildir.",13,MUTED,false));gap(body,10);
        add(body,button("Örnek Ürünleri Ekle","box",false,()->confirm("Örnek ürünler eklensin mi?","Örnek fiyatlar gerçek piyasa fiyatı değildir.",()->{
            example("Dahua 5 MP Bullet Kamera","Kamera",110000,150000);example("Dahua 8 Kanal XVR","Kayıt Cihazı",240000,320000);example("1 TB Güvenlik Diski","Disk",130000,180000);example("Cat6 UTP Kablo (305 m)","Aksesuar",220000,280000);example("Montaj ve İşçilik","İşçilik",0,200000);if(saved())toast("Örnek katalog hazır.");
        })));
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
                pdfWaves(c,0,595,32,false);pdfBrand(c,32,45,172,88);
                pdfText(c,"Teklif No: "+q.number,563,55,12,NAVY,true,Paint.Align.RIGHT);
                pdfText(c,"Tarih: "+date(q.created),563,73,11,NAVY,false,Paint.Align.RIGHT);
                pdfText(c,"Geçerlilik: "+q.validity+" Gün",563,91,11,NAVY,false,Paint.Align.RIGHT);
                int y=153;
                if(first){y=pdfWrap(c,"Sayın "+q.customer+",",32,y,531,13,0xff142031,true,3);if(!q.phone.isEmpty())y=pdfWrap(c,q.phone,32,y,531,10,0xff334155,false,2);if(!q.address.isEmpty())y=pdfWrap(c,q.address,32,y,531,10,0xff334155,false,3);y=pdfWrap(c,"Kamera güvenlik sistemi kurulum teklifimiz aşağıda sunulmuştur.",32,y+6,531,11,0xff142031,false,2)+10;}
                else y=pdfWrap(c,"Fiyat teklifi • Devam",32,y,531,12,NAVY,true,1)+8;
                paint.setColor(NAVY);c.drawRoundRect(32,y,563,y+28,5,5,paint);
                pdfText(c,"Ürün / Hizmet",42,y+18,10,WHITE,true,Paint.Align.LEFT);pdfText(c,"Adet",352,y+18,10,WHITE,true,Paint.Align.RIGHT);pdfText(c,"Birim Fiyat",445,y+18,10,WHITE,true,Paint.Align.RIGHT);pdfText(c,"Tutar",553,y+18,10,WHITE,true,Paint.Align.RIGHT);y+=28;
                while(index<q.lines.size()&&y+42<=600){Line l=q.lines.get(index++);paint.setColor(index%2==0?0xffedf3fa:WHITE);c.drawRect(32,y,563,y+42,paint);pdfWrap(c,l.name,42,y+15,250,10,0xff111827,false,2);pdfText(c,String.valueOf(l.qty),352,y+22,10,0xff111827,false,Paint.Align.RIGHT);pdfText(c,Money.format(l.price),445,y+22,10,0xff111827,false,Paint.Align.RIGHT);pdfText(c,Money.format(l.amount()),553,y+22,10,0xff111827,true,Paint.Align.RIGHT);paint.setColor(0xffd5e0eb);c.drawLine(32,y+42,563,y+42,paint);y+=42;}
                boolean last=index==q.lines.size();
                if(last){y+=22;pdfText(c,"Ara Toplam",340,y,11,0xff111827,true,Paint.Align.LEFT);pdfText(c,Money.format(q.subtotal()),553,y,11,0xff111827,true,Paint.Align.RIGHT);y+=18;pdfText(c,"İndirim",340,y,11,0xff111827,true,Paint.Align.LEFT);pdfText(c,"−"+Money.format(q.discount),553,y,11,0xff08733e,true,Paint.Align.RIGHT);y+=18;pdfText(c,"KDV (%"+q.vat+")",340,y,11,0xff111827,true,Paint.Align.LEFT);pdfText(c,Money.format(q.tax()),553,y,11,0xff111827,true,Paint.Align.RIGHT);y+=9;paint.setColor(BLUE_DARK);c.drawRoundRect(313,y,563,y+30,6,6,paint);pdfText(c,"Genel Toplam",324,y+20,12,WHITE,true,Paint.Align.LEFT);pdfText(c,Money.format(q.total()),553,y+20,12,WHITE,true,Paint.Align.RIGHT);y+=43;}
                // Notes use additional pages if the text needs more space.
                if(last){pdfFooter(c,q,page);doc.finishPage(p);page++;if(!q.notes.trim().isEmpty()){List<String> noteLines=pdfLines(q.notes,531,11,false);int ni=0;while(ni<noteLines.size()){PdfDocument.Page np=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,page).create());Canvas nc=np.getCanvas();nc.drawColor(PAPER);pdfWaves(nc,0,595,32,false);pdfBrand(nc,32,45,172,88);pdfText(nc,q.number+" • Notlar",563,61,12,NAVY,true,Paint.Align.RIGHT);int ny=160;while(ni<noteLines.size()&&ny<755){pdfText(nc,noteLines.get(ni++),32,ny,11,0xff142031,false,Paint.Align.LEFT);ny+=17;}pdfFooter(nc,q,page);doc.finishPage(np);page++;}}break;}
                pdfFooter(c,q,page);doc.finishPage(p);first=false;page++;
            }
            try(FileOutputStream out=new FileOutputStream(file)){doc.writeTo(out);}return file;
        }finally{doc.close();}
    }
    private void pdfFooter(Canvas c,Quote q,int page){
        pdfText(c,"Teklif geçerlilik süresi "+q.validity+" gündür.",32,779,10,0xff142031,false,Paint.Align.LEFT);
        pdfText(c,"Bizi tercih ettiğiniz için teşekkür ederiz.",32,793,10,0xff142031,false,Paint.Align.LEFT);
        pdfWaves(c,797,595,45,true);
        String contact=String.join("  •  ",nonempty(data.phone,data.email,data.address));
        if(!contact.isEmpty())pdfWrap(c,contact,22,824,551,8,WHITE,false,1);
        pdfText(c,String.valueOf(page),573,839,8,WHITE,false,Paint.Align.RIGHT);
    }
    private List<String> nonempty(String... s){List<String> r=new ArrayList<>();for(String x:s)if(!x.trim().isEmpty())r.add(x.trim());return r;}
    private void pdf(Quote q){
        begin("pdf","Teklif PDF Önizleme");try{File f=makePdf(q);try(PdfRenderer renderer=new PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY))){for(int i=0;i<renderer.getPageCount();i++){try(PdfRenderer.Page page=renderer.openPage(i)){int width=Math.min(850,Math.max(400,a.getResources().getDisplayMetrics().widthPixels-dp(28)));int height=width*page.getHeight()/page.getWidth();Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);bitmap.eraseColor(WHITE);page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);ImageView image=new ImageView(a);image.setAdjustViewBounds(true);image.setImageBitmap(bitmap);add(body,image);gap(body,12);}}}footer(button("PDF Paylaş","share",true,()->shareFile(f)));}catch(Exception ex){add(body,empty("PDF oluşturulamadı: "+ex.getMessage(),null,null));}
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
    private void pdfBrand(Canvas c,float x,float y,float w,float h){drawBird(c,x+w*.19f,y,w*.62f,h*.60f,NAVY);pdfText(c,"A N K A",x+w/2,y+h*.79f,25,NAVY,true,Paint.Align.CENTER);pdfText(c,"GÜVENLİK SİSTEMLERİ",x+w/2,y+h,12,NAVY,true,Paint.Align.CENTER);}
    private void pdfWaves(Canvas c,float top,float width,float height,boolean bottom){c.save();c.translate(0,top);drawWaves(c,width,height,bottom);c.restore();}
    private class Brand extends View{
        final boolean paper;Brand(boolean paper){super(a);this.paper=paper;setContentDescription("ANKA Güvenlik Sistemleri");}
        @Override protected void onMeasure(int w,int h){setMeasuredDimension(MeasureSpec.getSize(w),dp(142));}
        @Override protected void onDraw(Canvas c){int w=getWidth(),h=getHeight();int color=paper?NAVY:WHITE;drawBird(c,w*.32f,dp(3),w*.36f,dp(63),color);pdfText(c,"A N K A",w/2f,dp(102),dp(34),color,true,Paint.Align.CENTER);pdfText(c,"GÜVENLİK SİSTEMLERİ",w/2f,dp(126),dp(13),color,true,Paint.Align.CENTER);}
    }
    // Brand geometry is shared by dashboard and PDF, not separately generated artwork.
    private void drawBird(Canvas c,float x,float y,float w,float h,int color){
        android.graphics.drawable.Drawable mark=a.getDrawable(R.drawable.anka_mark).mutate();
        mark.setTint(color);mark.setBounds(Math.round(x),Math.round(y),Math.round(x+w),Math.round(y+h));mark.draw(c);
    }
    private class Waves extends View{final boolean bottom;Waves(boolean bottom){super(a);this.bottom=bottom;}@Override protected void onDraw(Canvas c){drawWaves(c,getWidth(),getHeight(),bottom);}}
    private void drawWaves(Canvas c,float w,float h,boolean bottom){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);if(bottom){p.setColor(NAVY);c.drawRect(0,h*.55f,w,h,p);}Path q=new Path();q.moveTo(0,h*.10f);q.cubicTo(w*.40f,h*.85f,w*.56f,h*1.00f,w,h*.07f);q.lineTo(w,h*.68f);q.cubicTo(w*.68f,h*.95f,w*.32f,h*.15f,0,h*.72f);q.close();p.setColor(0xff073776);c.drawPath(q,p);q=new Path();q.moveTo(0,h*.65f);q.cubicTo(w*.34f,h*.39f,w*.51f,h*1.15f,w,h*.28f);q.lineTo(w,h*.49f);q.cubicTo(w*.53f,h*1.32f,w*.34f,h*.55f,0,h*.83f);q.close();p.setColor(BLUE_DARK);c.drawPath(q,p);}
    private class Trend extends View {
        final long[] values;final String[] labels;Trend(long[] v,String[] l){super(a);values=v;labels=l;setContentDescription("Son altı ayın onaylanan teklif cirosu");}
        @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),left=dp(35),top=dp(12),right=w-dp(7),base=h-dp(25);long max=1;for(long v:values)max=Math.max(max,v);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStrokeWidth(dp(1));for(int i=0;i<=4;i++){float y=base-(base-top)*i/4;p.setColor(BORDER);c.drawLine(left,y,right,y,p);pdfText(c,i==0?"0":String.format(Money.TR,"%.0f",(max/100.0)*i/4),left-dp(4),y+dp(3),dp(9),MUTED,false,Paint.Align.RIGHT);}
            Path area=new Path(),line=new Path();for(int i=0;i<values.length;i++){float x=left+(right-left)*i/(values.length-1);float y=base-(base-top)*values[i]/max;if(i==0){line.moveTo(x,y);area.moveTo(x,base);area.lineTo(x,y);}else{line.lineTo(x,y);area.lineTo(x,y);}pdfText(c,labels[i],x,base+dp(17),dp(10),MUTED,false,Paint.Align.CENTER);}area.lineTo(right,base);area.close();p.setShader(new LinearGradient(0,top,0,base,0x772b87ff,0x08087cff,Shader.TileMode.CLAMP));p.setStyle(Paint.Style.FILL);c.drawPath(area,p);p.setShader(null);p.setColor(BLUE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));c.drawPath(line,p);p.setStyle(Paint.Style.FILL);for(int i=0;i<values.length;i++)c.drawCircle(left+(right-left)*i/(values.length-1),base-(base-top)*values[i]/max,dp(3),p);
        }
    }
    private class ProductArt extends View{
        final String category;ProductArt(String c){super(a);category=c;}
        @Override protected void onDraw(Canvas c){c.save();c.scale(getWidth()/64f,getHeight()/64f);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0xffc7d4df);
            if("Kamera".equals(category)){p.setShader(new LinearGradient(12,15,54,44,WHITE,0xff8296a8,Shader.TileMode.CLAMP));c.drawRoundRect(8,15,59,44,13,13,p);p.setShader(null);p.setColor(0xff74899d);c.drawOval(4,20,31,49,p);p.setColor(0xff162635);c.drawOval(7,22,28,47,p);p.setColor(0xff087cff);c.drawCircle(17,34,6,p);p.setColor(0xff07111f);c.drawCircle(17,34,4,p);p.setColor(0xff95b0c3);c.drawRoundRect(39,43,53,49,3,3,p);}
            else if("Kayıt Cihazı".equals(category)){p.setColor(0xff647483);Path v=new Path();v.moveTo(4,23);v.lineTo(54,16);v.lineTo(61,30);v.lineTo(12,38);v.close();c.drawPath(v,p);p.setColor(0xff28343f);c.drawRoundRect(12,30,61,43,3,3,p);p.setColor(GREEN);c.drawCircle(19,36,2,p);}
            else if("Disk".equals(category)){c.save();c.rotate(12,32,32);p.setColor(0xffcad4de);c.drawRoundRect(13,4,51,59,4,4,p);p.setColor(0xff8c9baa);c.drawCircle(32,26,15,p);p.setColor(0xffe2eaf1);c.drawCircle(32,26,12,p);p.setColor(0xff67788a);c.drawCircle(32,26,4,p);p.setStrokeWidth(3);c.drawLine(43,41,32,28,p);c.restore();}
            else if("Aksesuar".equals(category)){p.setColor(0xff0679e5);c.drawOval(5,15,59,54,p);p.setColor(0xff75bdff);for(int i=0;i<4;i++){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawOval(7+i*4,17+i*3,57-i*4,45-i*3,p);}p.setStyle(Paint.Style.FILL);}
            else{drawGlyph(c,11,11,42,"edit",BLUE);}c.restore();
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
