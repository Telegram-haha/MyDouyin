package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.content.Intent;
import android.net.Uri;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.*;

/**
 * Lightweight TVBox-compatible source importer.
 * Supports common TVBox JSON site lists, category/list/detail API responses,
 * and M3U playlists. Only HTTPS media URLs are passed to the built-in player.
 */
public class SourceManagerActivity extends Activity {
  private static final String PREF="manting_sources";
  private LinearLayout list;
  private TextView status;
  private final int bg=Color.rgb(7,16,31), panel=Color.rgb(18,37,66), fg=Color.rgb(244,247,255), muted=Color.rgb(155,174,201);
  private JSONArray sources=new JSONArray();
  private JSONObject activeSite;
  private String activeSourceName="";
  private String activeTypeId="",activeCategoryName="";
  private int activePage=1;
  private JSONArray activeVideos=new JSONArray();
  private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
  private TextView label(String s,int z,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(fg);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
  @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);try{sources=new JSONArray(getPreferences(0).getString("sources","[]"));}catch(Exception e){}build();renderSources();}
  private void build(){
    LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(22),dp(14),dp(22),dp(14));root.setBackgroundColor(bg);
    LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
    TextView title=label("曼婷资源中心",24,true);top.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));
    button(top,"添加配置",()->addSource());button(top,"返回",()->finish());root.addView(top);
    status=label("支持 TVBox JSON / CMS API、M3U、TXT、XMLTV；不执行外部 Spider/JAR/脚本。",12,false);status.setTextColor(muted);root.addView(status);
    ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
  }
  private void button(LinearLayout row,String s,Runnable r){TextView b=label(s,13,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(12),0,dp(12),0);b.setBackgroundColor(panel);b.setFocusable(true);b.setOnClickListener(v->r.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(40));p.leftMargin=dp(8);row.addView(b,p);}
  private void card(String title,String sub,String action,Runnable run){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.HORIZONTAL);c.setGravity(Gravity.CENTER_VERTICAL);c.setPadding(dp(14),dp(8),dp(14),dp(8));c.setBackgroundColor(panel);LinearLayout text=new LinearLayout(this);text.setOrientation(LinearLayout.VERTICAL);text.addView(label(title,16,true));TextView d=label(sub,11,false);d.setTextColor(muted);text.addView(d);c.addView(text,new LinearLayout.LayoutParams(0,dp(56),1));TextView a=label(action,13,true);a.setGravity(Gravity.CENTER);c.addView(a,new LinearLayout.LayoutParams(dp(86),dp(42)));c.setFocusable(true);c.setOnClickListener(v->run.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(7);list.addView(c,p);}
  private void renderSources(){list.removeAllViews();if(sources.length()==0){card("尚未添加数据源","添加 TVBox JSON 配置地址或 M3U 播放列表","添加",()->addSource());return;}
    for(int i=0;i<sources.length();i++){JSONObject o=sources.optJSONObject(i);if(o==null)continue;final int ix=i;String n=o.optString("name","数据源"),u=o.optString("url","");card(n,u,"打开",()->loadSource(ix));}
  }
  private void addSource(){
    LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);EditText n=new EditText(this);n.setSingleLine(true);n.setHint("来源名称（例如：官方直播清单）");EditText u=new EditText(this);u.setSingleLine(true);u.setHint("HTTPS TVBox JSON / M3U / TXT / XMLTV 地址");box.addView(n);box.addView(u);
    new AlertDialog.Builder(this).setTitle("添加个人数据源").setView(box).setNegativeButton("取消",null).setPositiveButton("导入",(d,w)->{String name=n.getText().toString().trim(),url=u.getText().toString().trim();if(name.isEmpty())name="我的数据源";if(!url.startsWith("https://")){message("目前仅接受 HTTPS 地址，以保护连接安全。");return;}JSONObject o=new JSONObject();try{o.put("name",name);o.put("url",url);sources.put(o);save();loadSource(sources.length()-1);}catch(Exception ignored){}}).show();
  }
  private void save(){getPreferences(0).edit().putString("sources",sources.toString()).apply();}
  private String fetch(String url)throws Exception{
    URL parsed=new URL(url);
    if(!"https".equalsIgnoreCase(parsed.getProtocol())||parsed.getHost()==null||parsed.getHost().isEmpty())throw new Exception("仅允许有效的 HTTPS 数据源地址");
    HttpURLConnection c=(HttpURLConnection)parsed.openConnection();c.setConnectTimeout(9000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","TVBox/1.0 (Android TV)");
    try{
      int code=c.getResponseCode();
      if(code>=300&&code<400)throw new Exception("数据源发生跳转，请填写最终 HTTPS 地址");
      if(code<200||code>=300)throw new Exception("HTTP "+code);
      int length=c.getContentLength();
      if(length>4*1024*1024)throw new Exception("数据源文件超过 4 MB，已停止读取以保护设备内存");
      InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n,total=0;
      while((n=in.read(buffer))!=-1){total+=n;if(total>4*1024*1024){in.close();throw new Exception("数据源文件超过 4 MB，已停止读取以保护设备内存");}out.write(buffer,0,n);}
      in.close();return new String(out.toByteArray(),"UTF-8");
    }finally{c.disconnect();}
  }
  private void loadSource(int ix){
    JSONObject src=sources.optJSONObject(ix);if(src==null)return;
    String url=src.optString("url","");activeSourceName=src.optString("name","数据源");
    status.setText("正在读取："+activeSourceName);
    new Thread(()->{
      try{
        String body=fetch(url);String trimmed=body.trim();
        if(trimmed.startsWith("#EXTM3U")){
          JSONArray items=parseM3u(body);runOnUiThread(()->showM3u(items));
        }else if(trimmed.startsWith("<tv")||trimmed.startsWith("<?xml")){
          JSONArray rows=parseXmltv(body);runOnUiThread(()->showEpg(rows));
        }else if(trimmed.startsWith("{")){
          JSONObject root=new JSONObject(body);runOnUiThread(()->showTvboxRoot(root));
        }else{
          JSONArray items=parseTxt(body);runOnUiThread(()->showM3u(items));
        }
      }catch(Exception e){
        runOnUiThread(()->{status.setText("读取失败："+e.getMessage());message("无法解析此地址。支持 TVBox JSON、M3U、TXT 和 XMLTV；仅处理声明式数据，不执行 Spider/JAR/JS/Python。");});
      }
    }).start();
  }
  private JSONArray parseM3u(String body){
    JSONArray out=new JSONArray();String title="频道",group="未分组";
    for(String raw:body.split("\\r?\\n")){
      String line=raw.trim();
      if(line.startsWith("#EXTINF")){
        int comma=line.lastIndexOf(',');
        if(comma>=0)title=line.substring(comma+1).trim();
        int groupStart=line.indexOf("group-title=\"");
        if(groupStart>=0){
          int valueStart=groupStart+13;
          int valueEnd=line.indexOf('\"',valueStart);
          if(valueEnd>valueStart)group=line.substring(valueStart,valueEnd);
        }
      }else if(line.startsWith("https://")){
        JSONObject o=new JSONObject();
        try{o.put("name",title);o.put("url",line);o.put("group",group);out.put(o);}catch(Exception ignored){}
        title="频道";
      }
    }
    return out;
  }
  private JSONArray parseTxt(String body){
    JSONArray out=new JSONArray();String group="未分组";
    for(String raw:body.split("\\r?\\n")){
      String line=raw.trim();if(line.isEmpty()||line.startsWith("#"))continue;
      if(line.contains("#genre#")){group=line.substring(0,line.indexOf("#genre#")).replace(",","").trim();if(group.isEmpty())group="未分组";continue;}
      int comma=line.indexOf(',');
      if(comma<=0)continue;
      String name=line.substring(0,comma).trim(),url=line.substring(comma+1).trim();
      if(!url.startsWith("https://"))continue;
      JSONObject o=new JSONObject();
      try{o.put("name",name);o.put("url",url);o.put("group",group);out.put(o);}catch(Exception ignored){}
    }
    return out;
  }
  private JSONArray parseTvboxLives(JSONObject root){
    JSONArray out=new JSONArray(),lives=root.optJSONArray("lives");
    if(lives==null)return out;
    for(int i=0;i<lives.length();i++){
      JSONObject group=lives.optJSONObject(i);if(group==null)continue;
      String groupName=group.optString("group",group.optString("name","直播频道"));
      JSONArray channels=group.optJSONArray("channels");if(channels==null)continue;
      for(int n=0;n<channels.length();n++){
        Object channel=channels.opt(n);String name="",url="";
        if(channel instanceof JSONArray){
          JSONArray pair=(JSONArray)channel;name=pair.optString(0,"频道");url=pair.optString(1,"");
        }else if(channel instanceof JSONObject){
          JSONObject item=(JSONObject)channel;name=item.optString("name","频道");url=item.optString("url","");
        }else if(channel instanceof String){
          String[] pair=((String)channel).split(",",2);if(pair.length==2){name=pair[0].trim();url=pair[1].trim();}
        }
        if(!name.isEmpty()&&url.startsWith("https://")){
          JSONObject item=new JSONObject();try{item.put("name",name);item.put("url",url);item.put("group",groupName);out.put(item);}catch(Exception ignored){}
        }
      }
    }
    return out;
  }
  private void showTvboxRoot(JSONObject root){
    list.removeAllViews();
    JSONArray lives=parseTvboxLives(root);
    JSONArray sites=root.optJSONArray("sites");if(sites==null)sites=root.optJSONArray("data");
    status.setText("TVBox 配置已解析：直播 "+lives.length()+" 条，采集站 "+(sites==null?0:sites.length())+" 个。Spider/JAR/JS/Python 扩展不会下载或执行。");
    if(lives.length()>0)card("直播清单 · "+lives.length()+" 条","已解析分组及 HTTPS 候选地址，播放前仍需核实授权","打开",()->showM3u(lives));
    JSONArray rawLives=root.optJSONArray("lives");
    if(rawLives!=null)for(int i=0;i<rawLives.length();i++){
      JSONObject group=rawLives.optJSONObject(i);if(group==null)continue;
      String playlistUrl=group.optString("url","");
      if(playlistUrl.startsWith("https://")){
        String groupName=group.optString("name","直播分组");
        card(groupName,"远程 M3U/TXT 直播清单 · 按需加载","读取",()->loadLivePlaylist(playlistUrl));
      }
    }
    if(sites!=null)for(int i=0;i<sites.length();i++){
      JSONObject site=sites.optJSONObject(i);if(site==null)continue;
      String name=site.optString("name",site.optString("key","影视站点"));
      String api=site.optString("api","");
      if(!api.startsWith("https://"))continue;
      final JSONObject selected=site;
      String note="标准 CMS API";
      if(!site.optString("jar","").isEmpty()||!site.optString("spider","").isEmpty())note+=" · 外部 Spider 已隔离";
      card(name,note+" · "+api,"进入",()->{activeSite=selected;loadClasses();});
    }
  }
  private void loadLivePlaylist(String url){
    status.setText("正在加载远程直播清单…");
    new Thread(()->{
      try{
        String body=fetch(url);String trimmed=body.trim();
        JSONArray items=trimmed.startsWith("#EXTM3U")?parseM3u(body):parseTxt(body);
        runOnUiThread(()->showM3u(items));
      }catch(Exception e){
        runOnUiThread(()->{status.setText("直播清单读取失败："+e.getMessage());message("未能读取该远程直播清单。只支持 HTTPS M3U/TXT，且不会将未经核验的频道标记为正版授权。");});
      }
    }).start();
  }
  private JSONArray parseXmltv(String body)throws Exception{
    JSONArray out=new JSONArray();
    org.xmlpull.v1.XmlPullParser parser=android.util.Xml.newPullParser();
    parser.setInput(new java.io.StringReader(body));
    JSONObject current=null;int event=parser.getEventType();
    while(event!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT){
      if(event==org.xmlpull.v1.XmlPullParser.START_TAG){
        String tag=parser.getName();
        if("programme".equals(tag)){
          current=new JSONObject();current.put("channel",parser.getAttributeValue(null,"channel"));
          current.put("start",parser.getAttributeValue(null,"start"));current.put("stop",parser.getAttributeValue(null,"stop"));
        }else if(current!=null&&"title".equals(tag)){
          current.put("title",parser.nextText());
        }else if(current!=null&&"desc".equals(tag)){
          current.put("description",parser.nextText());
        }
      }else if(event==org.xmlpull.v1.XmlPullParser.END_TAG&&"programme".equals(parser.getName())&&current!=null){
        out.put(current);current=null;
      }
      event=parser.next();
    }
    return out;
  }
  private void showEpg(JSONArray rows){
    list.removeAllViews();status.setText("XMLTV 节目表："+rows.length()+" 条节目资料（仅节目单，不是播放授权）。");
    for(int i=0;i<rows.length();i++){
      JSONObject p=rows.optJSONObject(i);if(p==null)continue;
      String title=p.optString("title","节目"),channel=p.optString("channel","未知频道");
      String time=p.optString("start","")+" — "+p.optString("stop","");
      card(title,"频道："+channel+" · "+time+"\n"+p.optString("description",""),"节目单",()->message("该 XMLTV 记录只提供节目名称和时间，不包含播放地址或版权授权。"));
    }
    if(rows.length()==0)card("没有节目记录","XMLTV 文件中暂未发现 programme 节点","返回",()->renderSources());
  }
  private void showM3u(JSONArray items){list.removeAllViews();status.setText("个人导入播放列表："+items.length()+" 个 HTTPS 条目。播放前必须确认你有合法观看权限，且来源允许当前地区访问。");ArrayList<String> urls=new ArrayList<>(),names=new ArrayList<>();for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);if(o==null)continue;String n=o.optString("name","频道"),u=o.optString("url","");urls.add(u);names.add(n);final int index=urls.size()-1;card(n,u,"播放",()->play(urls,names,index));}if(items.length()==0)card("没有可播放条目","仅识别 HTTPS 直链；网页地址不会冒充视频流","返回",()->renderSources());}
  private void showSites(JSONArray sites){list.removeAllViews();status.setText("识别到 "+sites.length()+" 个 TVBox 站点。选择一个站点读取分类和影视列表。");for(int i=0;i<sites.length();i++){JSONObject site=sites.optJSONObject(i);if(site==null)continue;String name=site.optString("name","影视站点"),api=site.optString("api","");if(api.isEmpty()||!api.startsWith("https://"))continue;final JSONObject chosen=site;card(name,api,"进入",()->{activeSite=chosen;loadClasses();});}if(list.getChildCount()==0)card("未发现 HTTPS 站点","配置中可能使用了不支持的格式或 HTTP 地址","返回",()->renderSources());}
  private String apiUrl(String suffix){String api=activeSite.optString("api","");return api+(api.contains("?")?"&":"?")+suffix;}
  private void loadClasses(){status.setText("正在读取 "+activeSite.optString("name","站点")+" 分类…");new Thread(()->{try{JSONObject data=new JSONObject(fetch(apiUrl("ac=list")));JSONArray classes=data.optJSONArray("class");if(classes==null)classes=data.optJSONArray("class_list");if(classes==null)throw new Exception("站点未返回标准分类列表");final JSONArray parsedClasses=classes;runOnUiThread(()->showClasses(parsedClasses));}catch(Exception e){runOnUiThread(()->{status.setText("分类读取失败："+e.getMessage());message("此站点可能不是标准采集 API，或需要专用解析器。");});}}).start();}
  private void showClasses(JSONArray classes){list.removeAllViews();status.setText("选择影视分类");for(int i=0;i<classes.length();i++){JSONObject c=classes.optJSONObject(i);if(c==null)continue;String name=c.optString("type_name",c.optString("name","分类")),id=c.optString("type_id",c.optString("id",""));card(name,"分类编号："+id,"浏览",()->loadVideos(id,name));}}
  private void loadVideos(String typeId,String category){
    activeTypeId=typeId;activeCategoryName=category;activePage=1;activeVideos=new JSONArray();
    loadVideoPage(false);
  }
  private void loadVideoPage(boolean append){
    status.setText("正在读取："+activeCategoryName+" · 第 "+activePage+" 页");
    new Thread(()->{
      try{
        String q="ac=videolist&pg="+activePage+"&pagesize=30"+(activeTypeId.isEmpty()?"":"&t="+enc(activeTypeId));
        JSONObject data=new JSONObject(fetch(apiUrl(q)));
        JSONArray rows=data.optJSONArray("list");if(rows==null)rows=data.optJSONArray("data");
        if(rows==null)throw new Exception("站点未返回标准影视列表");
        final JSONArray pageRows=rows;
        runOnUiThread(()->{
          if(!append)activeVideos=new JSONArray();
          for(int i=0;i<pageRows.length();i++){
            JSONObject item=pageRows.optJSONObject(i);if(item==null)continue;
            String id=item.optString("vod_id",item.optString("id",""));
            boolean duplicate=false;
            for(int n=0;n<activeVideos.length();n++){
              JSONObject prior=activeVideos.optJSONObject(n);
              if(prior!=null&&!id.isEmpty()&&id.equals(prior.optString("vod_id",prior.optString("id","")))){duplicate=true;break;}
            }
            if(!duplicate)activeVideos.put(item);
          }
          showVideos(pageRows.length()>0);
        });
      }catch(Exception e){
        runOnUiThread(()->{if(append)activePage--;status.setText("影视列表读取失败："+e.getMessage());message("该站点可能需要特殊 API 参数，当前通用采集接口无法解析。");});
      }
    }).start();
  }
  private void showVideos(boolean hasNextPage){
    list.removeAllViews();status.setText("影视条目："+activeVideos.length()+" · 第 "+activePage+" 页");
    for(int i=0;i<activeVideos.length();i++){
      JSONObject v=activeVideos.optJSONObject(i);if(v==null)continue;
      String name=v.optString("vod_name",v.optString("name","影视"));
      String id=v.optString("vod_id",v.optString("id",""));
      String remark=v.optString("vod_remarks","");
      card(name,remark,"详情",()->loadDetail(id,name));
    }
    if(hasNextPage)card("加载下一页","只在你选择后读取下一页，减少内存与流量","下一页",()->{activePage++;loadVideoPage(true);});
    else if(activeVideos.length()>0)card("已到列表末尾","当前数据源没有返回更多条目","完成",()->renderSources());
  }
  private void loadDetail(String id,String name){
    status.setText("正在读取："+name);
    new Thread(()->{
      try{
        JSONObject data=new JSONObject(fetch(apiUrl("ac=detail&ids="+enc(id))));
        JSONArray rows=data.optJSONArray("list");if(rows==null||rows.length()==0)throw new Exception("没有详情数据");
        JSONObject item=rows.optJSONObject(0);
        String from=item==null?"":item.optString("vod_play_from","");
        String play=item==null?"":item.optString("vod_play_url","");
        if(play.isEmpty())throw new Exception("该影片没有返回播放地址");
        runOnUiThread(()->showPlaySources(name,from,play));
      }catch(Exception e){runOnUiThread(()->{status.setText("详情读取失败："+e.getMessage());message("暂时无法解析此影片的播放线路。");});}
    }).start();
  }
  private void showPlaySources(String name,String sourceNames,String raw){
    String[] routes=raw.split("\\$\\$\\$",-1);
    String[] names=sourceNames==null?new String[0]:sourceNames.split("\\$\\$\\$",-1);
    if(routes.length<=1){showEpisodes(name,routes.length==0?raw:routes[0]);return;}
    list.removeAllViews();status.setText("发现 "+routes.length+" 条播放来源。只展示 HTTPS 直链；外部解析脚本不会执行。");
    for(int i=0;i<routes.length;i++){
      final String route=routes[i];final String routeName=i<names.length?names[i]:"线路 "+(i+1);
      int episodeCount=route.split("#").length;
      card(routeName,episodeCount+" 个分集 · 需逐条确认来源授权","查看",()->showEpisodes(name+" · "+routeName,route));
    }
  }
  private void showEpisodes(String name,String raw){
    list.removeAllViews();status.setText("个人数据源内容。播放前必须确认你有合法观看权限，且来源允许当前地区访问。");
    String[] episodes=raw.split("#");
    for(String episode:episodes){
      int p=episode.indexOf('
  private String enc(String s){try{return java.net.URLEncoder.encode(s,"UTF-8");}catch(Exception e){return s;}}
  private void playOne(String name,String url){ArrayList<String> u=new ArrayList<>(),n=new ArrayList<>();u.add(url);n.add(name);play(u,n,0);}
  private void play(ArrayList<String> urls,ArrayList<String> names,int index){
    new AlertDialog.Builder(this)
      .setTitle("个人来源播放确认")
      .setMessage("此地址来自你自行导入的第三方数据源，曼婷尚未核实其版权、免费状态或地区授权。只有在你确认自己有权观看、来源允许当前地区访问，且不涉及付费订阅或 DRM 绕过时，才可继续。")
      .setNegativeButton("取消",null)
      .setPositiveButton("我确认有合法观看权限", (dialog,which) -> {
        Intent i=new Intent(this,PlaybackActivity.class);
        i.putStringArrayListExtra("urls",urls);
        i.putStringArrayListExtra("titles",names);
        i.putExtra("index",index);
        startActivity(i);
      }).show();
  }
  private void message(String s){new AlertDialog.Builder(this).setMessage(s).setPositiveButton("知道了",null).show();}
}
);if(p<0)continue;
      String epName=episode.substring(0,p).trim(),url=episode.substring(p+1).trim();
      if(!url.startsWith("https://"))continue;
      card(name+" · "+epName,url,"播放",()->playOne(name+" · "+epName,url));
    }
    if(list.getChildCount()==0)card("未找到可直接播放的 HTTPS 地址","可能需要专用解析器或版权方官方播放器","返回",()->renderSources());
  }
  private String enc(String s){try{return java.net.URLEncoder.encode(s,"UTF-8");}catch(Exception e){return s;}}
  private void playOne(String name,String url){ArrayList<String> u=new ArrayList<>(),n=new ArrayList<>();u.add(url);n.add(name);play(u,n,0);}
  private void play(ArrayList<String> urls,ArrayList<String> names,int index){
    new AlertDialog.Builder(this)
      .setTitle("个人来源播放确认")
      .setMessage("此地址来自你自行导入的第三方数据源，曼婷尚未核实其版权、免费状态或地区授权。只有在你确认自己有权观看、来源允许当前地区访问，且不涉及付费订阅或 DRM 绕过时，才可继续。")
      .setNegativeButton("取消",null)
      .setPositiveButton("我确认有合法观看权限", (dialog,which) -> {
        Intent i=new Intent(this,PlaybackActivity.class);
        i.putStringArrayListExtra("urls",urls);
        i.putStringArrayListExtra("titles",names);
        i.putExtra("index",index);
        startActivity(i);
      }).show();
  }
  private void message(String s){new AlertDialog.Builder(this).setMessage(s).setPositiveButton("知道了",null).show();}
}
