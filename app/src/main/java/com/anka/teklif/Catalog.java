package com.anka.teklif;

import android.content.Context;
import android.util.AtomicFile;
import android.util.JsonReader;
import android.util.JsonToken;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** CC0 camera catalog and sourced accessory facts, separate from user prices and quote snapshots. */
final class Catalog {
    static final String BASE="https://www.cctv-database.com";
    static final String[] BRANDS={"Dahua","Hikvision","HiLook","Uniview"};
    static final int MAX_RECORDS=120000;
    private final AtomicFile cache;
    private final Context context;
    Catalog(Context context){this.context=context.getApplicationContext();cache=new AtomicFile(new File(context.getFilesDir(),"cctv-catalog-v2.json"));}
    static final class Item {
        String brand="",model="",category="",spec="",source="",type="",subCategory="",imageAsset="",megapixels="",photoModel="",photoBrand="";
        boolean turkey;
        String key(){return category+"|"+brand.toUpperCase(Locale.ROOT)+"|"+model.toUpperCase(Locale.ROOT);}
        String name(){return "Kamera".equals(category)?model:brand+" "+model;}
        String search(){return (name()+" "+spec+" "+category).toLowerCase(Locale.ROOT);}
        JSONObject json() throws JSONException {return new JSONObject().put("brand",brand).put("model",model).put("category",category).put("spec",spec).put("source",source).put("turkey",turkey).put("subCategory",subCategory).put("type",type).put("megapixels",megapixels).put("photoModel",photoModel).put("photoBrand",photoBrand);}
        static Item read(JSONObject o){
            Item i=new Item();i.brand=o.optString("brand");i.model=o.optString("model");i.category=o.optString("category");i.spec=o.optString("spec");i.source=o.optString("source");i.turkey=o.optBoolean("turkey");i.subCategory=o.optString("subCategory");i.type=o.optString("type");i.megapixels=o.optString("megapixels");i.photoModel=o.optString("photoModel");i.photoBrand=o.optString("photoBrand");
            if("Kamera".equals(i.category)){
                if(i.subCategory.isEmpty())i.subCategory="|IP kamera|";
                if(i.type.isEmpty()){String first=i.spec.split(" • ",2)[0].trim();if(first.toLowerCase(Locale.ROOT).endsWith("kamera"))i.type=first;}
                if(i.megapixels.isEmpty()){Matcher m=Pattern.compile("(?i)(\\d+(?:[.,]\\d+)?)\\s*MP").matcher(i.spec);if(m.find())i.megapixels=m.group(1).replace(",",".");}
                if(i.photoModel.isEmpty()){i.photoModel=i.model;i.photoBrand=i.brand;}
            }
            return i;
        }
    }
    static final class Snapshot {
        final List<Item> items; final long updated;
        Snapshot(List<Item> items,long updated){this.items=Collections.unmodifiableList(items);this.updated=updated;}
    }
    Snapshot load() throws Exception {
        byte[] bytes;
        try{bytes=cache.readFully();}catch(IOException e){
            try(InputStream in=context.getAssets().open("catalog_seed.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>32*1024*1024)throw new IOException("Katalog sınırı aşıldı.");}bytes=out.toByteArray();
            }
        }
        JSONObject o=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
        JSONArray array=o.getJSONArray("items"); ArrayList<Item> items=new ArrayList<>();
        for(int n=0;n<array.length();n++)items.add(Item.read(array.getJSONObject(n)));
        if(items.isEmpty())throw new IOException("Boş katalog.");
        List<Item> merged=withAccessories(groupCameras(items));attachImages(merged);return new Snapshot(merged,o.getLong("updated"));
    }
    private void attachImages(List<Item> items) {
        try(InputStream in=context.getAssets().open("product_images.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            JSONObject root=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
            JSONObject images=root.optJSONObject("images");if(images==null)return;
            for(Item item:items){String path=images.optString(item.key(),"");if(path.startsWith("product_images/"))item.imageAsset=path;}
        }catch(Exception ignored){/* A missing photo manifest means an intentionally blank photo slot. */}
    }
    private List<Item> withAccessories(List<Item> main) throws Exception {
        // Always merge bundled accessory facts, including with previously cached camera catalogs.
        LinkedHashMap<String,Item> merged=new LinkedHashMap<>();
        for(Item item:main)merged.putIfAbsent(item.key(),item);
        try(InputStream in=context.getAssets().open("catalog_accessories.json"); ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[8192];int n;
            while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>2*1024*1024)throw new IOException("Aksesuar kataloğu sınırı aşıldı.");}
            JSONArray items=new JSONArray(new String(out.toByteArray(),StandardCharsets.UTF_8));
            for(int i=0;i<items.length();i++){
                Item item=Item.read(items.getJSONObject(i));merged.put(item.key(),item);
            }
        }
        // Keep the camera/recorder order intact; categories expose accessories directly.
        return new ArrayList<>(merged.values());
    }
    Snapshot refresh() throws Exception {
        LinkedHashMap<String,Item> items=new LinkedHashMap<>();
        downloadType("cameras.json",false,items);
        downloadType("nvrs.json",true,items);
        // Never overwrite working cache with an empty, incomplete or changed response.
        for(String brand:BRANDS)for(String cat:new String[]{"Kamera","Kayıt Cihazı"}){
            boolean found=false;for(Item i:items.values())if(i.brand.equals(brand)&&i.category.equals(cat)){found=true;break;}
            if(!found)throw new IOException("Katalog kaynağı eksik yanıt verdi.");
        }
        ArrayList<Item> sorted=new ArrayList<>(items.values());
        sorted.sort(Comparator.comparing((Item i)->!i.turkey).thenComparing(i->i.brand).thenComparing(i->i.model));
        if(sorted.size()<5000)throw new IOException("Katalog eksik.");
        long now=System.currentTimeMillis();
        JSONArray array=new JSONArray();for(Item i:sorted)array.put(i.json());
        byte[] bytes=new JSONObject().put("updated",now).put("items",array).toString().getBytes(StandardCharsets.UTF_8);
        FileOutputStream out=cache.startWrite();
        try{out.write(bytes);cache.finishWrite(out);}catch(Exception e){cache.failWrite(out);throw e;}
        List<Item> merged=withAccessories(groupCameras(sorted));attachImages(merged);return new Snapshot(merged,now);
    }
    private static List<Item> groupCameras(List<Item> source){
        LinkedHashMap<String,Item> grouped=new LinkedHashMap<>();
        for(Item original:source){
            if(!"Kamera".equals(original.category)||("Genel".equals(original.brand)&&!original.photoModel.isEmpty())){
                grouped.putIfAbsent(original.key(),original);continue;
            }
            StringJoiner connection=new StringJoiner(" / ");
            for(String part:original.subCategory.split("\\|"))if(!part.isEmpty())connection.add(part.replace(" kamera",""));
            String mp=original.megapixels==null?"":original.megapixels.trim();
            if(mp.toLowerCase(Locale.ROOT).endsWith("mp"))mp=mp.substring(0,mp.length()-2).trim();
            String kind=original.type==null||original.type.isEmpty()?"Genel kamera":original.type;
            String model=(connection.length()==0?"IP":connection.toString())+" "+kind+" • "+(mp.isEmpty()?"MP bilgisi belirtilmemiş":mp+" MP");
            Item item=new Item();item.brand="Genel";item.model=model;item.category="Kamera";item.type=kind;
            item.megapixels=mp;item.subCategory=original.subCategory;item.source=original.source;
            item.photoModel=original.model;item.photoBrand=original.brand;item.turkey=original.turkey;
            item.spec=mp.isEmpty()?"Megapiksel bilgisi belirtilmemiş":mp+" MP";
            Item previous=grouped.get(item.key());
            if(previous==null)grouped.put(item.key(),item);
            else{
                if(previous.source.isEmpty()&&!item.source.isEmpty()){previous.source=item.source;previous.photoModel=item.photoModel;previous.photoBrand=item.photoBrand;}
                if(item.turkey)previous.turkey=true;
            }
        }
        return new ArrayList<>(grouped.values());
    }
    private static void downloadType(String file,boolean recorder,Map<String,Item> out) throws Exception {
        Map<String,Item> stage=new LinkedHashMap<>();
        try{fetch(BASE+"/"+file,recorder,stage);checkBrandCoverage(stage);}
        catch(Exception e){stage.clear();fetch("https://raw.githubusercontent.com/ch-bas/cctv-camera-database/main/data/"+file,recorder,stage);checkBrandCoverage(stage);}
        out.putAll(stage);
    }
    private static void checkBrandCoverage(Map<String,Item> stage) throws IOException {
        for(String brand:BRANDS){boolean found=false;for(Item i:stage.values())if(i.brand.equals(brand)){found=true;break;}if(!found)throw new IOException("Eksik marka: "+brand);}
    }
    private static void fetch(String url,boolean recorder,Map<String,Item> out) throws Exception {
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
        conn.setConnectTimeout(15000);conn.setReadTimeout(45000);conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Accept","application/json");
        try{
            if(conn.getResponseCode()!=200)throw new IOException("Katalog sunucusu: HTTP "+conn.getResponseCode());
            try(JsonReader r=new JsonReader(new InputStreamReader(conn.getInputStream(),StandardCharsets.UTF_8))){
                parse(r,recorder,out);
                if(r.peek()!=JsonToken.END_DOCUMENT)throw new IOException("Geçersiz katalog sonu.");
            }
        }finally{conn.disconnect();}
    }
    static void parse(JsonReader r,boolean recorder,Map<String,Item> out) throws IOException {
        int count=0;r.beginArray();
        while(r.hasNext()){
            if(++count>MAX_RECORDS)throw new IOException("Katalog sınırı aşıldı.");
            Item i=new Item();i.category=recorder?"Kayıt Cihazı":"Kamera";
            LinkedHashMap<String,String> specs=new LinkedHashMap<>();String connectivity="",features="";
            r.beginObject();
            while(r.hasNext()){
                String field=r.nextName();
                switch(field){
                    case "brand":i.brand=value(r);break;
                    case "model":i.model=value(r);break;
                    case "type":case "kind":i.type=value(r);break;
                    case "ip_rating":specs.put("Koruma",value(r));break;
                    case "resolution":nested(r,specs,"label","Çözünürlük","megapixels","MP");i.megapixels=specs.getOrDefault("MP","");break;
                    case "lens":nested(r,specs,"focal_length_mm","Lens (mm)");break;
                    case "night_vision":nested(r,specs,"range_m","Gece görüşü (m)");break;
                    case "channels":nested(r,specs,"ip","IP kanal","analog","Analog kanal");break;
                    case "storage":if(recorder)nested(r,specs,"bays","Disk yuvası","max_capacity_per_bay_tb","Disk başına TB");else r.skipValue();break;
                    case "poe":nested(r,specs,"ports","PoE port");break;
                    case "audio":nested(r,specs,"microphone","Mikrofon","two_way","Çift yönlü ses");break;
                    case "connectivity":connectivity=readValues(r);break;
                    case "features":features=readValues(r);break;
                    case "markets":i.turkey=containsTurkey(r);break;
                    case "sources":i.source=firstSource(r);break;
                    default:r.skipValue();
                }
            }
            r.endObject();
            String brand=canonical(i.brand);if(brand==null||i.model.isEmpty())continue;i.brand=brand;
            if(!recorder){
                i.subCategory=classifyCamera(connectivity,features);
                if(!connectivity.isEmpty())specs.put("Bağlantı",connectivity.replace("coax","Koaksiyel"));
                if(connectivity.contains("coax")||connectivity.contains("analog"))specs.put("Video formatı",i.subCategory.substring(1,i.subCategory.length()-1).replace("|",", ").replace(" kamera",""));
            }
            String type=translatedType(i.type);i.type=type;
            StringJoiner description=new StringJoiner(" • ");if(!type.isEmpty())description.add(type);
            for(Map.Entry<String,String> s:specs.entrySet())if(!s.getValue().isEmpty())description.add(s.getKey()+": "+s.getValue());
            i.spec=description.toString();
            if(!recorder){i.photoModel=i.model;i.photoBrand=i.brand;}
            out.putIfAbsent(i.key(),i);
        }
        r.endArray();
    }
    private static String readValues(JsonReader r) throws IOException{
        StringJoiner values=new StringJoiner(" ");
        if(r.peek()==JsonToken.BEGIN_ARRAY){r.beginArray();while(r.hasNext()){String v=value(r);if(!v.isEmpty())values.add(v);}r.endArray();}
        else {String v=value(r);if(!v.isEmpty())values.add(v);}
        return values.toString().toLowerCase(Locale.ROOT);
    }
    private static String classifyCamera(String connectivity,String features){
        String c=connectivity.toLowerCase(Locale.ROOT),f=features.toLowerCase(Locale.ROOT);
        if(c.contains("coax")||c.contains("analog")){
            ArrayList<String> formats=new ArrayList<>();
            if(f.contains("ahd"))formats.add("AHD kamera");
            if(f.matches(".*\\b(?:hd[- ]?)?tvi\\b.*"))formats.add("HD-TVI kamera");
            if(f.matches(".*\\b(?:hd[- ]?)?cvi\\b.*"))formats.add("HD-CVI kamera");
            if(f.matches(".*\\b(?:cvbs|pal|ntsc)\\b.*"))formats.add("Analog kamera");
            StringJoiner out=new StringJoiner("|","|","|");for(String v:formats)out.add(v);return out.toString();
        }
        return c.contains("wifi")||c.contains("wi-fi")?"|Wi-Fi kamera|":"|IP kamera|";
    }
    private static String canonical(String s){for(String b:BRANDS)if(b.equalsIgnoreCase(s))return b;return null;}
    private static String value(JsonReader r) throws IOException {
        JsonToken t=r.peek();String s;
        if(t==JsonToken.STRING||t==JsonToken.NUMBER)s=r.nextString();
        else if(t==JsonToken.BOOLEAN)s=r.nextBoolean()?"Var":"Yok";
        else{r.skipValue();return "";}
        s=s.trim();return s.length()>512?s.substring(0,512):s;
    }
    private static void nested(JsonReader r,Map<String,String> out,String... fields) throws IOException{
        if(r.peek()!=JsonToken.BEGIN_OBJECT){r.skipValue();return;}
        r.beginObject();while(r.hasNext()){
            String n=r.nextName(),label=null;
            for(int j=0;j<fields.length;j+=2)if(fields[j].equals(n)){label=fields[j+1];break;}
            if(label==null)r.skipValue();else out.put(label,value(r));
        }r.endObject();
    }
    private static boolean containsTurkey(JsonReader r) throws IOException{
        if(r.peek()!=JsonToken.BEGIN_ARRAY){r.skipValue();return false;}
        boolean found=false;r.beginArray();while(r.hasNext()){
            String s=value(r);if(s.equalsIgnoreCase("TR")||s.equalsIgnoreCase("Turkey")||s.equalsIgnoreCase("Türkiye"))found=true;
        }r.endArray();return found;
    }
    private static String firstSource(JsonReader r) throws IOException{
        if(r.peek()!=JsonToken.BEGIN_ARRAY){r.skipValue();return "";}
        String source="";r.beginArray();while(r.hasNext()){
            String s=value(r);if(source.isEmpty()&&s.startsWith("https://"))source=s;
        }r.endArray();return source;
    }
    private static String translatedType(String s){
        switch(s.toLowerCase(Locale.ROOT)){
            case "bullet":return "Bullet kamera";case "dome":return "Dome kamera";case "turret":return "Turret kamera";
            case "ptz":return "PTZ kamera";case "box":return "Box kamera";case "fisheye":return "Balıkgözü kamera";
            case "panoramic":return "Panoramik kamera";case "dual-lens":return "Çift lensli kamera";
            case "nvr":return "NVR";case "dvr":return "DVR";case "xvr":return "XVR";case "hybrid":return "Hibrit kayıt cihazı";
            default:return s;
        }
    }
}
