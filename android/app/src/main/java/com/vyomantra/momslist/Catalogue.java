package com.vyomantra.momslist;

import java.util.*;
import java.io.*;

/** In-memory offline search. Index once on a worker, materialise at most five UI rows. */
final class Catalogue {
    static final String[][] QUICK={
        {"Rice","அரிசி","चावल","ಅಕ್ಕಿ","బియ్యం","അരി","arisi chawal akki biyyam ari"},
        {"Milk","பால்","दूध","ಹಾಲು","పాలు","പാൽ","paal doodh haalu palu"},
        {"Toor dal","துவரம் பருப்பு","अरहर दाल","ತೊಗರಿ ಬೇಳೆ","కంది పప్పు","തുവര പരിപ്പ്","thuvaram paruppu arhar"},
        {"Tomato","தக்காளி","टमाटर","ಟೊಮೇಟೊ","టమాటా","തക്കാളി","thakkali tamatar"},
        {"Onion","வெங்காயம்","प्याज","ಈರುಳ್ಳಿ","ఉల్లిపాయ","ഉള്ളി","vengayam pyaz"},
        {"Wheat atta","கோதுமை மாவு","आटा","ಗೋಧಿ ಹಿಟ್ಟು","గోధుమ పిండి","ഗോതമ്പ് പൊടി","gothumai"},
        {"Sugar","சர்க்கரை","चीनी","ಸಕ್ಕರೆ","చక్కెర","പഞ്ചസാര","sakkarai cheeni"},
        {"Salt","உப்பு","नमक","ಉಪ್ಪು","ఉప్పు","ഉപ്പ്","uppu namak"},
        {"Cooking oil","சமையல் எண்ணெய்","तेल","ಎಣ್ಣೆ","నూనె","എണ്ണ","ennai tel"},
        {"Potato","உருளைக்கிழங்கு","आलू","ಆಲೂಗಡ್ಡೆ","బంగాళాదుంప","ഉരുളക്കിഴങ്ങ്","aloo urulai"},
        {"Tea powder","தேயிலை","चाय पत्ती","ಚಹಾ ಪುಡಿ","టీ పొడి","ചായപ്പൊടി","chai"},
        {"Bread","பிரெட்","ब्रेड","ಬ್ರೆಡ್","బ్రెడ్","ബ്രെഡ്",""},
        {"Soap","சோப்பு","साबुन","ಸಾಬೂನು","సబ్బు","സോപ്പ്","sabun"},
        {"Detergent","சலவைத் தூள்","डिटर्जेंट","ಡಿಟರ್ಜೆಂಟ್","డిటర్జెంట్","ഡിറ്റർജന്റ്",""}};

    static String norm(String s){return s.trim().toLowerCase(Locale.ROOT);}
    static final class Product {
        final String name,key,group,file;
        final String[] labels;
        final int unit;
        Product(String name,String group,String file,String[] labels,int unit){
            this.name=name;this.group=group;this.file=file;this.labels=labels;
            this.key=norm(name);this.unit=unit;
        }
        String title(int lang){return labels==null?name:labels[lang];}
        int rank(String term){
            if(key.equals(term))return 0;
            if(labels!=null)for(String alias:labels)if(alias.equalsIgnoreCase(term))return 0;
            if(key.startsWith(term))return 1;
            int pos=key.indexOf(term);
            if(labels!=null)for(String alias:labels)if(norm(alias).contains(term))return 2;
            if(pos>0)return key.charAt(pos-1)==' '?2:3;
            return -1;
        }
    }
    final ArrayList<Product> index=new ArrayList<>();
    final HashMap<String,String> icons=new HashMap<>();
    Catalogue(android.content.res.AssetManager assets)throws IOException{
        Set<String> files=new HashSet<>(Arrays.asList(assets.list("product-icons")));
        Set<String> seen=new HashSet<>();
        try(BufferedReader br=new BufferedReader(new InputStreamReader(assets.open("product-icons/icon-manifest.csv"),"UTF-8"))){
            br.readLine();
            String row;
            while((row=br.readLine())!=null){
                String[] c=row.split(",");
                if(c.length!=3||!seen.add(norm(c[1])))continue;
                String[] labels=null;
                int unit=Arrays.asList("Rice","Millets and grains","Pulses","Flours","Vegetables","Fruits","Meat and seafood").contains(c[0])?1:0;
                for(int i=0;i<QUICK.length;i++)if(QUICK[i][0].equalsIgnoreCase(c[1])){
                    labels=QUICK[i];unit=i==1||i==8?3:i>10?0:1;break;
                }
                index.add(new Product(c[1],c[0],c[2],labels,unit));
                if(files.contains(c[2])){
                    icons.put(norm(c[1]),c[2]);
                    if(labels!=null)for(int j=0;j<6;j++)icons.put(norm(labels[j]),c[2]);
                }
            }
        }
        for(int i=0;i<QUICK.length;i++)if(!seen.contains(norm(QUICK[i][0])))
            index.add(new Product(QUICK[i][0],"","",QUICK[i],i==1||i==8?3:i>10?0:1));
    }
    List<Product> search(String query){
        String term=norm(query);
        if(term.isEmpty())return Collections.emptyList();
        ArrayList<Product> top=new ArrayList<>(5);
        int[] scores=new int[5];
        for(Product product:index){
            int score=product.rank(term);
            if(score<0)continue;
            int at=0;
            while(at<top.size()&&scores[at]<=score)at++;
            if(at==5)continue;
            if(top.size()==5)top.remove(4);
            for(int j=top.size();j>at;j--)scores[j]=scores[j-1];
            scores[at]=score;top.add(at,product);
        }
        return top;
    }
}
