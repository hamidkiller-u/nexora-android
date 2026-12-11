package ir.nexora.android.ui;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import ir.nexora.android.core.*;
import ir.nexora.android.vpn.NexoraVpnService;
import java.util.*;

/** Native recycling: only visible cards are inflated, including the two-column layout. */
final class ServerListAdapter extends BaseAdapter {
  final MainActivity a;final String layout;final int columns;
  List<Profile> profiles=Collections.emptyList();
  ServerListAdapter(MainActivity activity,String layout){a=activity;this.layout=layout;columns=layout.equals("grid")?2:1;}
  void submit(List<Profile> values){profiles=values;notifyDataSetChanged();}
  public int getCount(){return (profiles.size()+columns-1)/columns;}
  public Object getItem(int position){return profiles.get(position*columns);}
  public long getItemId(int position){return position;}
  public View getView(int position,View convertView,ViewGroup parent){
    LinearLayout row;
    if(convertView==null){
      row=a.row();row.setGravity(Gravity.TOP);row.setPadding(0,0,0,a.dp(8));
      for(int i=0;i<columns;i++){Card card=new Card();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(a.dp(3),0,a.dp(3),0);row.addView(card,lp);}
    }else row=(LinearLayout)convertView;
    for(int i=0;i<columns;i++){
      Card card=(Card)row.getChildAt(i);int index=position*columns+i;
      card.setVisibility(index<profiles.size()?View.VISIBLE:View.INVISIBLE);
      if(index<profiles.size())card.bind(profiles.get(index));
    }
    return row;
  }
  final class Card extends LinearLayout {
    Profile profile;final TextView title,flag,subtitle,ping,favorite;
    Card(){
      super(a);setOrientation(VERTICAL);int pad=a.dp(layout.equals("compact")?8:12);setPadding(pad,pad,pad,pad);
      LinearLayout heading=a.row();title=a.text("",layout.equals("readable")?20:15,MainActivity.INK,true);a.right(title);
      title.setMaxLines(layout.equals("compact")?1:layout.equals("readable")?3:2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
      a.weighted(heading,title);flag=a.text("",22,MainActivity.INK,false);flag.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);heading.addView(flag,new LinearLayout.LayoutParams(a.dp(36),-2));addView(heading);
      subtitle=a.text("",12,MainActivity.MUTED,false);a.right(subtitle);addView(subtitle);
      LinearLayout controls=a.row();favorite=a.cardIcon("☆","",()->a.toggleFavorite(profile));controls.addView(favorite,new LinearLayout.LayoutParams(a.dp(36),a.dp(44)));
      controls.addView(a.cardIcon("✎",MainActivity.tx("ویرایش کانفیگ","Edit profile"),()->a.editConfig(profile)),new LinearLayout.LayoutParams(a.dp(36),a.dp(44)));
      controls.addView(a.cardIcon("⋮",MainActivity.tx("گزینه‌ها","Options"),()->a.profileOptions(profile)),new LinearLayout.LayoutParams(a.dp(28),a.dp(44)));
      controls.addView(new View(a),new LinearLayout.LayoutParams(0,1,1));
      ping=a.text("",12,MainActivity.GOLD,true);ping.setPadding(a.dp(8),a.dp(5),a.dp(8),a.dp(5));ping.setTextDirection(View.TEXT_DIRECTION_LTR);ping.setBackground(a.shape(MainActivity.BG,8));ping.setOnClickListener(v->a.pingProfile(profile));controls.addView(ping);addView(controls);
      setOnClickListener(v->a.selectServer(profile));setOnLongClickListener(v->{a.profileOptions(profile);return true;});
    }
    void bind(Profile p){
      profile=p;Profile selected=a.selectedProfile();boolean chosen=selected!=null&&selected.id.equals(p.id);
      boolean connected=NexoraVpnService.phase.equals("connected")&&p.id.equals(NexoraVpnService.connectedProfileId);
      String icon=CountryNames.flag(p.name);flag.setText(icon);flag.setVisibility(icon.isEmpty()?View.GONE:View.VISIBLE);flag.setContentDescription(a.countryLabel(p));
      title.setText(a.translateProfileNames()?CountryNames.withoutFlags(a.displayName(p)):p.name);subtitle.setText(p.protocolLabel()+(connected?MainActivity.tx(" · متصل"," · Connected"):chosen?MainActivity.tx(" · انتخاب‌شده"," · Selected"):""));
      subtitle.setTextColor(connected?MainActivity.GREEN:MainActivity.MUTED);favorite.setText(p.favorite?"★":"☆");favorite.setContentDescription(MainActivity.tx("علاقه‌مندی ","Favorite ")+p.name);
      ping.setText(a.pingLabel(p));ping.setTextColor(p.pingStatus>0?MainActivity.GOLD:MainActivity.MUTED);ping.setContentDescription(MainActivity.tx("تست پینگ ","Test ping ")+p.name);
      GradientDrawable border=a.shape(a.serverCardBackground(connected),16);if(chosen||connected)border.setStroke(a.dp(2),connected?MainActivity.GREEN:MainActivity.GOLD);setBackground(border);
    }
  }
}
