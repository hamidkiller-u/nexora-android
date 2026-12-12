package ir.nexora.android.ui;

import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.util.*;

/** One recycled compact row per profile. Selection never recreates the page. */
final class ServerListAdapter extends BaseAdapter {
  final MainActivity a;
  List<Profile> profiles=Collections.emptyList();
  ServerListAdapter(MainActivity activity,String ignored){a=activity;}
  void submit(List<Profile> values){profiles=values;notifyDataSetChanged();}
  public int getCount(){return profiles.size();}
  public Object getItem(int position){return profiles.get(position);}
  public long getItemId(int position){return profiles.get(position).id.hashCode();}
  public boolean hasStableIds(){return true;}
  public View getView(int position,View convertView,ViewGroup parent){
    Card row=convertView instanceof Card?(Card)convertView:new Card();row.bind(profiles.get(position));return row;
  }
  final class Card extends LinearLayout {
    Profile profile;final TextView title,flag,subtitle,ping,selected;final LinearLayout surface;
    Card(){
      super(a);setOrientation(VERTICAL);setPadding(0,0,0,a.dp(6));
      surface=a.row();surface.setMinimumHeight(a.dp(82));surface.setPadding(a.dp(10),a.dp(10),a.dp(8),a.dp(10));
      LinearLayout badge=a.column();badge.setGravity(Gravity.CENTER);flag=a.text("",23,MainActivity.INK,false);flag.setGravity(Gravity.CENTER);badge.addView(flag);
      selected=a.text("",10,MainActivity.GOLD,true);selected.setGravity(Gravity.CENTER);badge.addView(selected);
      LinearLayout info=a.column();info.setPadding(a.dp(6),0,a.dp(6),0);
      title=a.text("",15,MainActivity.INK,true);a.right(title);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(title);
      subtitle=a.text("",12,MainActivity.MUTED,false);a.right(subtitle);subtitle.setMaxLines(1);subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(subtitle);
      ping=a.text("",12,MainActivity.MUTED,true);ping.setGravity(Gravity.CENTER);ping.setMaxLines(2);ping.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);ping.setPadding(a.dp(4),a.dp(4),a.dp(4),a.dp(4));
      ping.setOnClickListener(v->a.pingProfile(profile));ping.setFocusable(true);
      View more=a.icon("more",MainActivity.tx("گزینه‌های سرور","Server options"),()->a.profileOptions(profile));more.setBackgroundColor(android.graphics.Color.TRANSPARENT);
      if(Language.english){surface.addView(badge,new LinearLayout.LayoutParams(a.dp(40),-2));a.weighted(surface,info);surface.addView(ping,new LinearLayout.LayoutParams(a.dp(76),a.dp(48)));surface.addView(more,new LinearLayout.LayoutParams(a.dp(36),a.dp(48)));}
      else{surface.addView(more,new LinearLayout.LayoutParams(a.dp(36),a.dp(48)));surface.addView(ping,new LinearLayout.LayoutParams(a.dp(76),a.dp(48)));a.weighted(surface,info);surface.addView(badge,new LinearLayout.LayoutParams(a.dp(40),-2));}
      addView(surface,new LinearLayout.LayoutParams(-1,-2));
      surface.setOnClickListener(v->a.selectServer(profile));surface.setOnLongClickListener(v->{a.profileOptions(profile);return true;});surface.setFocusable(true);
    }
    void bind(Profile p){
      profile=p;Profile current=a.selectedProfile();boolean chosen=current!=null&&current.id.equals(p.id);
      boolean connected=NexoraVpnService.phase.equals("connected")&&p.id.equals(NexoraVpnService.connectedProfileId);
      String name=a.displayName(p),country=CountryNames.metadataLabel(p.name)?"":CountryNames.flag(p.name);flag.setText(country.isEmpty()?"◎":country);flag.setContentDescription(a.countryLabel(p));
      title.setText(a.translateProfileNames()?CountryNames.withoutFlags(name):name);
      selected.setText(connected?"●":chosen?"✓":"");selected.setTextColor(connected?MainActivity.GREEN:MainActivity.GOLD);
      subtitle.setText((p.favorite?"★ · ":"")+p.protocolLabel()+(connected?MainActivity.tx(" · متصل"," · Connected"):chosen?MainActivity.tx(" · انتخاب‌شده"," · Selected"):""));subtitle.setTextColor(connected?MainActivity.GREEN:MainActivity.MUTED);
      ping.setText(a.pingLabel(p));ping.setContentDescription(MainActivity.tx("تست پینگ ","Test ping ")+name);
      int color=p.pingStatus>0?(p.pingStatus<300?MainActivity.GREEN:MainActivity.GOLD):MainActivity.MUTED;ping.setTextColor(color);
      GradientDrawable bg=a.shape(connected?a.serverCardBackground(true):chosen?a.palette.tint(.08f):MainActivity.CARD,12);bg.setStroke(a.dp(1),connected?MainActivity.GREEN:chosen?MainActivity.GOLD:MainActivity.LINE);
      surface.setBackground(new RippleDrawable(ColorStateList.valueOf(a.palette.tint(.12f)),bg,null));
      surface.setContentDescription(name+" · "+p.protocolLabel()+(chosen?MainActivity.tx(" · انتخاب‌شده"," · Selected"):""));surface.setTag("server:"+p.id);
    }
  }
}
