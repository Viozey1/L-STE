package com.anka.teklif;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

/** Local persistent storage. Quotes retain snapshots of products and customer information. */
final class Store {
    static final String[] CATEGORIES = {"Kamera","Kayıt Cihazı","HDD / SD","Aksesuar","PoE Switch","Adaptör","Kablo","İşçilik"};
    final List<Product> products = new ArrayList<>();
    final List<Customer> customers = new ArrayList<>();
    final List<Quote> quotes = new ArrayList<>();
    final SharedPreferences prefs;
    String phone="", email="", address="";
    int nextNumber=1;
    Store(Context context) {
        prefs=context.getSharedPreferences("anka_data_v1",Context.MODE_PRIVATE);
        try {
            JSONObject data = new JSONObject(prefs.getString("data","{}"));
            JSONArray p=data.optJSONArray("products"), c=data.optJSONArray("customers"), q=data.optJSONArray("quotes");
            if(p!=null) for(int i=0;i<p.length();i++){Product item=Product.read(p.getJSONObject(i));if("BNC / Konnektör".equals(item.category)||"Power Jak".equals(item.category)||"Montaj".equals(item.category))item.category="Aksesuar";if("Kamera".equals(item.category)&&!item.catalogKey.isEmpty())continue;products.add(item);}
            if(c!=null) for(int i=0;i<c.length();i++) customers.add(Customer.read(c.getJSONObject(i)));
            if(q!=null) for(int i=0;i<q.length();i++) quotes.add(Quote.read(q.getJSONObject(i)));
            nextNumber=Math.max(1,data.optInt("nextNumber",1));
            phone=data.optString("phone"); email=data.optString("email"); address=data.optString("address");
        } catch(JSONException ex) { throw new IllegalStateException("Kayıt verileri okunamadı.",ex); }
        if(!prefs.getBoolean("category_only_catalog_v1",false)){
            products.clear();
            save();
            prefs.edit().putBoolean("category_only_catalog_v1",true).commit();
        }
    }
    boolean save() {
        try {
            JSONObject data = new JSONObject(); JSONArray p=new JSONArray(), c=new JSONArray(), q=new JSONArray();
            for(Product x:products) p.put(x.json()); for(Customer x:customers) c.put(x.json()); for(Quote x:quotes) q.put(x.json());
            data.put("products",p).put("customers",c).put("quotes",q).put("nextNumber",nextNumber).put("phone",phone).put("email",email).put("address",address);
            return prefs.edit().putString("data",data.toString()).commit();
        } catch(JSONException ex) { return false; }
    }
    static String id() { return UUID.randomUUID().toString(); }
    static final class Product {
        String id=Store.id(), name="", category="Kamera", catalogKey="", catalogSpec="", catalogSource=""; long cost,price;
        JSONObject json() throws JSONException { return new JSONObject().put("id",id).put("name",name).put("category",category).put("cost",cost).put("price",price).put("catalogKey",catalogKey).put("catalogSpec",catalogSpec).put("catalogSource",catalogSource); }
        static Product read(JSONObject j) { Product p=new Product(); p.id=j.optString("id",p.id); p.name=j.optString("name"); p.category=j.optString("category","Kamera"); p.cost=j.optLong("cost"); p.price=j.optLong("price"); p.catalogKey=j.optString("catalogKey"); if(p.catalogKey.startsWith("BNC / Konnektör|")||p.catalogKey.startsWith("Power Jak|")||p.catalogKey.startsWith("Montaj|"))p.catalogKey="Aksesuar|"+p.catalogKey.substring(p.catalogKey.indexOf("|")+1); p.catalogSpec=j.optString("catalogSpec"); p.catalogSource=j.optString("catalogSource"); return p; }
    }
    static final class Customer {
        String id=Store.id(),name="",phone="",address="";
        JSONObject json() throws JSONException { return new JSONObject().put("id",id).put("name",name).put("phone",phone).put("address",address); }
        static Customer read(JSONObject j) { Customer c=new Customer(); c.id=j.optString("id",c.id); c.name=j.optString("name"); c.phone=j.optString("phone"); c.address=j.optString("address"); return c; }
    }
    static final class Line {
        String productId="",name="",category=""; int qty=1; long price,cost;
        static Line from(Product p) { Line l=new Line(); l.productId=p.id; l.name=p.name; l.category=p.category; l.price=p.price; l.cost=p.cost; return l; }
        long amount(){return qty*price;}
        JSONObject json() throws JSONException { return new JSONObject().put("productId",productId).put("name",name).put("category",category).put("qty",qty).put("price",price).put("cost",cost); }
        static Line read(JSONObject j) { Line l=new Line(); l.productId=j.optString("productId"); l.name=j.optString("name"); l.category=j.optString("category"); l.qty=j.optInt("qty",1); l.price=j.optLong("price"); l.cost=j.optLong("cost"); return l; }
    }
    static final class Quote {
        String id=Store.id(),number="", customer="",phone="",address="",notes="",status="Bekliyor";
        long created=System.currentTimeMillis(),discount=0; int vat=0,validity=7;
        final List<Line> lines=new ArrayList<>();
        long subtotal(){long n=0;for(Line l:lines)n+=l.amount();return n;}
        long cost(){long n=0;for(Line l:lines)n+=l.cost*l.qty;return n;}
        long total(){return Money.total(subtotal(),discount,vat);}
        long profit(){return Money.net(subtotal(),discount)-cost();}
        long tax(){return Money.vat(Money.net(subtotal(),discount),vat);}
        JSONObject json() throws JSONException { JSONArray a=new JSONArray();for(Line l:lines)a.put(l.json());return new JSONObject().put("id",id).put("number",number).put("customer",customer).put("phone",phone).put("address",address).put("notes",notes).put("status",status).put("created",created).put("discount",discount).put("vat",vat).put("validity",validity).put("lines",a);}
        static Quote read(JSONObject j) throws JSONException { Quote q=new Quote();q.id=j.optString("id",q.id);q.number=j.optString("number");q.customer=j.optString("customer");q.phone=j.optString("phone");q.address=j.optString("address");q.notes=j.optString("notes");q.status=j.optString("status","Bekliyor");q.created=j.optLong("created",q.created);q.discount=j.optLong("discount");q.vat=j.optInt("vat");q.validity=j.optInt("validity",7);JSONArray a=j.optJSONArray("lines");if(a!=null)for(int i=0;i<a.length();i++)q.lines.add(Line.read(a.getJSONObject(i)));return q;}
        Quote copy(){try{return read(json());}catch(JSONException ex){throw new IllegalStateException(ex);}}
    }
}

