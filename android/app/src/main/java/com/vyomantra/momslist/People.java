package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.ContactsContract.CommonDataKinds.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.*;
import org.json.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** One selected contact, via Android's picker. Never request full address book access. */
final class People {
    static final int PHONE=171, EMAIL=172, SCAN=173;
    final MainActivity a;
    final Chats chats;
    People(MainActivity app,Chats c){a=app;chats=c;}
    String handle(){return a.account.getString("handle","");}
    String link(){return InviteLinks.BASE+"user-"+handle();}
    void share(){a.send("Find me on Mom’s List · @"+handle()+"\n"+link());}
    static String parse(String value){
        if(value==null||value.length()>8192)return "";
        for(String s:value.trim().split("\\s+")){
            for(String prefix:new String[]{InviteLinks.BASE+"user-",InviteLinks.HANDOFF+"user-"}){
                if(s.startsWith(prefix)&&s.substring(prefix.length()).matches("[a-z][a-z0-9_]{2,23}"))return s.substring(prefix.length());
            }
        }
        return "";
    }
    boolean incoming(Intent i){
        String s=parse(Intent.ACTION_SEND.equals(i.getAction())?i.getStringExtra(Intent.EXTRA_TEXT):i.getDataString());
        if(s.isEmpty())return false;
        a.showOnStart=false;a.dismissWelcome();a.prefs.edit().putString("contactLink",s).apply();
        if(a.me.isEmpty())a.tip("Sign in to add @"+s);else a.screen(6);
        return true;
    }
    void request(String name){
        String s=parse(name);
        final String h=s.isEmpty()?name.replaceFirst("^@","").toLowerCase(Locale.ROOT):s;
        if(!h.matches("[a-z][a-z0-9_]{2,23}")){a.tip("Enter a username or profile link");return;}
        if(h.equals(handle())){a.tip("That's your own profile");return;}
        a.confirm("Add @"+h+"?","They’ll see your username and can accept or decline.",()->
            chats.api(Cloud.obj("op","request","handle",h),v->{a.tip(v.optString("notice"));chats.home();}));
    }
    void pending(){
        String h=a.prefs.getString("contactLink","");
        if(!h.isEmpty()&&!handle().isEmpty()){
            a.prefs.edit().remove("contactLink").apply();request(h);
        }
    }
    void menu(){
        LinearLayout p=a.line(true);Dialog d=a.sheet(p);
        a.heavy(a.put(p,a.label("Add a contact",22,a.INK,true),0,false));
        a.menuAction(d,p,"search","Username or profile link",()->a.prompt("Username or link",this::request),false);
        a.menuAction(d,p,"profile","My QR code",this::qr,false);
        a.menuAction(d,p,"photo","Scan QR with camera",()->launch(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),SCAN),false);
        a.menuAction(d,p,"share","Share my profile",this::share,false);
        a.menuAction(d,p,"call","Pick a phone number",()->lookup(true),false);
        a.menuAction(d,p,"groups","Pick an email address",()->lookup(false),false);
    }
    void lookup(boolean phone){
        a.confirm("Look up one contact?","A fingerprint of just this detail is sent for matching. It may identify the person. They need a verified detail and discovery enabled.",()->
            launch(new Intent(Intent.ACTION_PICK,phone?Phone.CONTENT_URI:Email.CONTENT_URI),phone?PHONE:EMAIL));
    }
    void launch(Intent i,int code){
        try{a.sharing=true;a.startActivityForResult(i,code);}
        catch(Exception e){a.sharing=false;a.tip("Picker unavailable. Try a username or profile link.");}
    }
    void qr(){
        try{
            int size=600;
            BitMatrix matrix=new MultiFormatWriter().encode(link(),BarcodeFormat.QR_CODE,size,size);
            int[] pixels=new int[size*size];
            for(int y=0;y<size;y++)for(int x=0;x<size;x++)pixels[y*size+x]=matrix.get(x,y)?0xff123a30:Color.WHITE;
            ImageView image=new ImageView(a);image.setAdjustViewBounds(true);
            image.setImageBitmap(Bitmap.createBitmap(pixels,size,size,Bitmap.Config.ARGB_8888));
            image.setContentDescription("Profile QR for @"+handle());
            LinearLayout p=a.line(true);Dialog d=a.sheet(p);
            a.heavy(a.centered(p,"@"+handle(),22,a.INK,true,0));
            a.put(p,image,12,false);image.setMaxHeight(a.dp(310));
            a.put(p,a.button("Share",a.GREEN,b->{d.dismiss();share();}),12,false);
            a.put(p,a.link("Done",b->d.dismiss()),4,false);
        }catch(Exception e){a.tip("QR unavailable. Share your link instead.");}
    }
    void result(int code,Intent data){
        try{
            if(code==SCAN){
                Bitmap bmp=(Bitmap)data.getExtras().get("data");
                int w=bmp.getWidth(),h=bmp.getHeight();
                int[] pixels=new int[w*h];bmp.getPixels(pixels,0,w,0,0,w,h);
                BinaryBitmap image=new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w,h,pixels)));
                String name=parse(new MultiFormatReader().decode(image).getText());
                if(name.isEmpty())throw new IllegalArgumentException();
                request(name);return;
            }
            Uri u=data.getData();
            if(u==null||!"content".equals(u.getScheme())||!android.provider.ContactsContract.AUTHORITY.equals(u.getAuthority()))throw new IllegalArgumentException();
            String value;
            try(android.database.Cursor c=a.getContentResolver().query(u,new String[]{code==PHONE?Phone.NUMBER:Email.ADDRESS},null,null,null)){
                if(c==null||!c.moveToFirst())throw new IllegalArgumentException();
                value=c.getString(0).trim();
            }
            if(code==PHONE){
                String digits=value.replaceAll("[^0-9]","");
                if(digits.length()==10&&!value.startsWith("+"))digits="91"+digits;
                value="tel:"+digits;
            }else value="mail:"+value.toLowerCase(Locale.ROOT);
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex=new StringBuilder();
            for(byte b:digest)hex.append(String.format(Locale.ROOT,"%02x",b&255));
            chats.api(Cloud.obj("op","lookup","hash",hex.toString()),r->{
                String match=r.optString("match");
                if(!match.isEmpty())request(match);
                else a.confirm("No verified match",r.optString("notice","Try their verified email or share your profile link instead. Share now?"),this::share);
            });
        }catch(Exception e){a.tip("Couldn’t read this selection. Try their username.");}
    }
}
