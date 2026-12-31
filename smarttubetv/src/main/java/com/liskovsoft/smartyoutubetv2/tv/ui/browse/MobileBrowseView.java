package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.models.search.MediaServiceSearchTagProvider;
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SearchView;
import com.liskovsoft.smartyoutubetv2.common.prefs.AccountsData;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** First native mobile catalog; the TV browse fragment and playback activity remain unchanged. */
final class MobileBrowseView extends LinearLayout implements BrowseView, SearchView {
    private final BrowseActivity activity;
    private final BrowsePresenter browse;
    private SearchPresenter search;
    private final ArrayList<BrowseSection> sections = new ArrayList<>();
    private final ArrayList<Object> rows = new ArrayList<>();
    private final Set<Video> requested = new HashSet<>();
    private final RecyclerView list;
    private final FeedAdapter adapter = new FeedAdapter();
    private final ProgressBar progress;
    private final TextView title, empty;
    private final LinearLayout nav, toolbar, chips;
    private final HorizontalScrollView chipScroller;
    private int selected = -1, previous = -1;
    private boolean searching, destroyed, library;
    private static final int LIBRARY = -100;
    private String query = "";
    private static final int FG=Color.WHITE, MUTED=0xffaaaaaa, BG=0xff000000;

    MobileBrowseView(BrowseActivity activity) {
        super(activity); this.activity=activity;
        browse=BrowsePresenter.instance(activity);
        setOrientation(VERTICAL); setBackgroundColor(BG); setFitsSystemWindows(true);
        toolbar=new LinearLayout(activity); toolbar.setGravity(Gravity.CENTER_VERTICAL); toolbar.setPadding(dp(12),0,dp(8),0);
        MobileIcon logo=new MobileIcon("brand",true);
        toolbar.addView(logo,new LayoutParams(dp(32),dp(32)));
        title=text("TubeBridge",22); title.setTypeface(Typeface.DEFAULT,Typeface.BOLD); title.setPadding(dp(8),0,0,0); title.setSingleLine(true);
        toolbar.addView(title,new LayoutParams(0,dp(48),1)); title.setGravity(Gravity.CENTER_VERTICAL);
        MobileIcon find=iconButton("search",getContext().getString(R.string.title_search)); find.setOnClickListener(v -> openSearch()); toolbar.addView(find,new LayoutParams(dp(48),dp(48)));
        MobileIcon more=iconButton("more",local("Разделы","Sections")); more.setOnClickListener(v -> showSections(v)); toolbar.addView(more,new LayoutParams(dp(48),dp(48)));
        MobileIcon settings=iconButton("settings",local("Настройки","Settings")); settings.setOnClickListener(v -> selectById(MediaGroup.TYPE_SETTINGS)); toolbar.addView(settings,new LayoutParams(dp(48),dp(48)));
        addView(toolbar,new LayoutParams(-1,dp(56)));
        chipScroller=new HorizontalScrollView(activity); chipScroller.setHorizontalScrollBarEnabled(false);
        chips=new LinearLayout(activity);chips.setGravity(Gravity.CENTER_VERTICAL);chips.setPadding(dp(12),0,dp(12),0);
        chipScroller.addView(chips,new FrameLayout.LayoutParams(-2,-1));addView(chipScroller,new LayoutParams(-1,dp(46)));chipScroller.setVisibility(GONE);
        progress=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal); progress.setIndeterminate(true); progress.setVisibility(INVISIBLE); addView(progress,new LayoutParams(-1,dp(3)));
        FrameLayout body=new FrameLayout(activity); list=new RecyclerView(activity); list.setLayoutManager(new LinearLayoutManager(activity)); list.setAdapter(adapter); list.setItemAnimator(null);
        body.addView(list,new FrameLayout.LayoutParams(-1,-1));
        empty=text("",16); empty.setGravity(Gravity.CENTER); empty.setPadding(dp(24),dp(20),dp(24),dp(20)); empty.setVisibility(GONE); body.addView(empty,new FrameLayout.LayoutParams(-1,-1));
        addView(body,new LayoutParams(-1,0,1));
        View line=new View(activity); line.setBackgroundColor(0xff303030); addView(line,new LayoutParams(-1,dp(1)));
        nav=new LinearLayout(activity); nav.setGravity(Gravity.CENTER); nav.setBackgroundColor(0xff0c0c0c); addView(nav,new LayoutParams(-1,dp(64))); rebuildNav();
        list.addOnScrollListener(new RecyclerView.OnScrollListener(){ @Override public void onScrolled(RecyclerView rv,int dx,int dy){
            if(library || dy<=0 || rows.isEmpty() || !rv.canScrollVertically(-1) || rv.canScrollVertically(1)) return;
            Object item=rows.get(rows.size()-1); if(!(item instanceof Video)) return;
            Video v=(Video)item; if(v.getGroup()==null || v.getGroup().getMediaGroup()==null) return;
            if(searching ? search==null||search.hasPendingActions() : browse.hasPendingActions()) return;
            if(requested.add(v)) { if(searching) search.onScrollEnd(v); else browse.onScrollEnd(v); }
        }});
    }
    void initialize(){browse.setView(this); browse.onViewInitialized();}
    void resume(){if(!destroyed && !searching && !library) browse.onViewResumed();}
    void pause(){if(!destroyed && !searching && !library) browse.onViewPaused();}
    void destroy(){destroyed=true; if(search!=null) search.onViewDestroyed(); browse.onViewDestroyed();}
    boolean back(){if(searching){ leaveSearch(); if(previous==LIBRARY)openLibrary();else selectById(previous); return true;} if(library){selectById(MediaGroup.TYPE_HOME);return true;} return false;}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private String local(String ru,String en){return "ru".equals(Locale.getDefault().getLanguage())?ru:en;}
    private TextView text(String value,int sp){TextView t=new TextView(activity); t.setText(value); t.setTextSize(sp); t.setTextColor(FG); return t;}
    private TextView button(String value,String desc){TextView t=text(value,24); t.setGravity(Gravity.CENTER); t.setContentDescription(desc); t.setClickable(true); return t;}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;}
    private MobileIcon iconButton(String type,String description){MobileIcon icon=new MobileIcon(type,false);icon.setContentDescription(description);icon.setClickable(true);return icon;}
    private void rebuildNav(){
        nav.removeAllViews();
        tab(MediaGroup.TYPE_HOME,"home",local("Главная","Home"));
        tab(MediaGroup.TYPE_SHORTS,"shorts","Shorts");
        tab(MediaGroup.TYPE_MUSIC,"music",local("Музыка","Music"));
        tab(MediaGroup.TYPE_SUBSCRIPTIONS,"subs",local("Подписки","Subs"));
        tab(LIBRARY,"library",local("Библиотека","Library"));
    }
    private void tab(int id,String glyph,String name){
        boolean active=!searching&&(library?id==LIBRARY:selected==id);
        LinearLayout cell=new LinearLayout(activity);cell.setOrientation(VERTICAL);cell.setGravity(Gravity.CENTER);
        MobileIcon iv=new MobileIcon(glyph,active);if(active)iv.setBackground(round(0xff333333,18));
        cell.addView(iv,new LayoutParams(dp(54),dp(32)));
        TextView t=text(name,10);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);t.setTextColor(active?FG:MUTED);
        cell.addView(t,new LayoutParams(-1,dp(22)));cell.setContentDescription(name);cell.setSelected(active);
        cell.setOnClickListener(v->{if(id==LIBRARY)openLibrary();else selectById(id);});nav.addView(cell,new LayoutParams(0,-1,1));
    }
    private void openLibrary(){
        if(!AccountsData.instance(activity).isPasswordAccepted())return;
        leaveSearch();library=true;selected=LIBRARY;title.setText(local("Библиотека","Library"));resetRows();
        int[] ids={MediaGroup.TYPE_HISTORY,MediaGroup.TYPE_USER_PLAYLISTS,MediaGroup.TYPE_CHANNEL_UPLOADS,MediaGroup.TYPE_SETTINGS};
        for(int id:ids)for(BrowseSection section:sections)if(section.getId()==id&&section.isEnabled()){rows.add(section);break;}
        adapter.notifyDataSetChanged();progress.setVisibility(INVISIBLE);rebuildNav();rebuildChips();
    }
    private void rebuildChips(){
        chips.removeAllViews();
        boolean visible=!library&&!searching&&(selected==MediaGroup.TYPE_HOME||selected==MediaGroup.TYPE_MUSIC||selected==MediaGroup.TYPE_GAMING||selected==MediaGroup.TYPE_LIVE||selected==MediaGroup.TYPE_TRENDING);
        chipScroller.setVisibility(visible?VISIBLE:GONE);if(!visible)return;
        for(int id:new int[]{MediaGroup.TYPE_HOME,MediaGroup.TYPE_MUSIC,MediaGroup.TYPE_LIVE,MediaGroup.TYPE_GAMING,MediaGroup.TYPE_TRENDING}){
            for(BrowseSection section:sections)if(section.getId()==id){
                TextView chip=text(id==MediaGroup.TYPE_HOME?local("Все","All"):section.getTitle(),14);
                chip.setGravity(Gravity.CENTER);chip.setPadding(dp(12),0,dp(12),0);chip.setTextColor(FG);GradientDrawable shape=round(selected==id?0xff333333:BG,16);if(selected!=id)shape.setStroke(dp(1),0xff343434);chip.setBackground(shape);if(selected==id)chip.setText("✓  "+chip.getText());
                LayoutParams lp=new LayoutParams(-2,dp(32));lp.setMargins(0,0,dp(8),0);chips.addView(chip,lp);chip.setOnClickListener(v->selectById(id));break;
            }
        }
    }
    private void showSections(View anchor){PopupMenu p=new PopupMenu(activity,anchor);for(BrowseSection s:sections)p.getMenu().add(0,s.getId(),0,s.getTitle());if(activity.getSharedPreferences("tube_device_mode",Context.MODE_PRIVATE).getBoolean("force_mobile",false))p.getMenu().add(0,-200,0,local("Автоопределение при следующем запуске","Auto-detect on next launch"));p.setOnMenuItemClickListener(i->{if(i.getItemId()==-200){activity.getSharedPreferences("tube_device_mode",Context.MODE_PRIVATE).edit().remove("force_mobile").apply();android.widget.Toast.makeText(activity,local("Перезапустите приложение","Restart the app"),android.widget.Toast.LENGTH_LONG).show();}else selectById(i.getItemId());return true;});p.show();}
    private void selectById(int id){for(int i=0;i<sections.size();i++)if(sections.get(i).getId()==id&&sections.get(i).isEnabled()){selectSection(i,true);return;}android.widget.Toast.makeText(activity,local("Раздел недоступен","Section unavailable"),android.widget.Toast.LENGTH_SHORT).show();}
    private void openSearch(){if(!AccountsData.instance(activity).isPasswordAccepted())return; EditText field=new EditText(activity);field.setSingleLine(true);field.setText(query);field.setHint(R.string.title_search);field.setImeOptions(EditorInfo.IME_ACTION_SEARCH); AlertDialog dialog=new AlertDialog.Builder(activity).setTitle(R.string.title_search).setView(field).setPositiveButton(R.string.title_search,(d,w)->submit(field.getText().toString())).setNegativeButton(android.R.string.cancel,null).create();field.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEARCH){dialog.dismiss();submit(field.getText().toString());return true;}return false;});dialog.setOnShowListener(d->{field.requestFocus();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);});dialog.show();}
    private void submit(String value){value=value.trim();if(value.isEmpty()||destroyed||!AccountsData.instance(activity).isPasswordAccepted())return; if(!searching)previous=selected; library=false; searching=true;query=value;title.setText(query);resetRows();rebuildNav();rebuildChips();search=SearchPresenter.instance(activity);search.setView(this);search.onSearch(value);}
    private void leaveSearch(){if(!searching)return;searching=false;if(search!=null){search.disposeActions();search=null;}title.setText("TubeBridge");}
    private void resetRows(){rows.clear();requested.clear();adapter.notifyDataSetChanged();empty.setVisibility(GONE);empty.setOnClickListener(null);list.scrollToPosition(0);}
    @Override public void addSection(int index,BrowseSection section){if(section==null)return;sections.remove(section);sections.add(index<0?sections.size():Math.min(index,sections.size()),section);}
    @Override public void removeSection(BrowseSection section){sections.remove(section);}
    @Override public void removeAllSections(){sections.clear();}
    @Override public void selectSection(int index,boolean focus){if(destroyed||sections.isEmpty()||index<0)return;leaveSearch();library=false;BrowseSection s=sections.get(Math.min(index,sections.size()-1));selected=s.getId();title.setText(selected==MediaGroup.TYPE_HOME?"TubeBridge":s.getTitle());resetRows();rebuildNav();rebuildChips();browse.onSectionFocused(selected);}
    @Override public void updateSection(VideoGroup group){if(!searching&&!library)apply(group);}
    @Override public void updateSearch(VideoGroup group){if(searching)apply(group);}
    private void apply(VideoGroup g){if(destroyed||g==null)return; if(g.getAction()==VideoGroup.ACTION_REPLACE)resetRows(); List<Video> vs=g.getVideos();if(vs==null)return;int a=g.getAction();if(a==VideoGroup.ACTION_REMOVE||a==VideoGroup.ACTION_REMOVE_AUTHOR){for(int i=rows.size()-1;i>=0;i--)if(rows.get(i) instanceof Video){Video old=(Video)rows.get(i);for(Video v:vs)if(a==VideoGroup.ACTION_REMOVE?old.equals(v):old.channelId!=null&&old.channelId.equals(v.channelId)){rows.remove(i);break;}}}else if(a==VideoGroup.ACTION_SYNC){for(Video v:vs){int i=rows.indexOf(v);if(i>=0)rows.set(i,v);}}else{int at=0;for(Video v:vs){if(v==null||rows.contains(v))continue;if(a==VideoGroup.ACTION_PREPEND)rows.add(at++,v);else rows.add(v);}}adapter.notifyDataSetChanged();if(!rows.isEmpty())empty.setVisibility(GONE);}
    @Override public void updateSection(SettingsGroup g){if(searching||library||destroyed||g==null)return;resetRows();if(g.getItems()!=null)rows.addAll(g.getItems());adapter.notifyDataSetChanged();}
    @Override public void clearSection(BrowseSection s){if(!searching&&!library)resetRows();}
    @Override public void selectSectionItem(int index){if(index>=0&&index<rows.size())list.scrollToPosition(index);}
    @Override public void selectSectionItem(Video item){int i=rows.indexOf(item);if(i>=0)list.scrollToPosition(i);}
    @Override public void showError(ErrorFragmentData d){if(destroyed||searching||library||d==null)return;empty.setText(d.getMessage()+"\n\n"+d.getActionText());empty.setVisibility(VISIBLE);empty.setOnClickListener(v->d.onAction());}
    @Override public void showProgressBar(boolean show){if(!destroyed&&!library){progress.setVisibility(show?VISIBLE:INVISIBLE);if(!show&&searching&&rows.isEmpty()){empty.setText(local("Нет результатов","No results"));empty.setVisibility(VISIBLE);}}}
    @Override public boolean isProgressBarShowing(){return progress.getVisibility()==VISIBLE;}
    @Override public void focusOnContent(){}
    @Override public boolean isEmpty(){return rows.isEmpty();}
    @Override public void updateBadge(){}
    @Override public void clearSearch(){if(searching)resetRows();}
    @Override public void clearSearchTags(){}
    @Override public void removeSearchTag(Tag tag){}
    @Override public void setTagsProvider(MediaServiceSearchTagProvider provider){}
    @Override public void startSearch(String text){if(text!=null&&!text.trim().isEmpty())submit(text);else openSearch();}
    @Override public String getSearchText(){return query;}
    @Override public void startVoiceRecognition(){openSearch();}
    @Override public void finishReally(){back();}
    private void click(Video v){if(searching&&search!=null){search.onVideoItemSelected(v);search.onVideoItemClicked(v);}else{browse.onVideoItemSelected(v);browse.onVideoItemClicked(v);}}
    private void menu(Video v){if(searching&&search!=null)search.onVideoItemLongClicked(v);else browse.onVideoItemLongClicked(v);}
    private final class FeedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder>{
        @Override public int getItemCount(){return rows.size();}
        @Override public int getItemViewType(int i){return rows.get(i) instanceof BrowseSection?2:rows.get(i) instanceof SettingsItem?1:0;}
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent,int type){return type==2?new LibraryHolder():type==1?new SettingHolder():new VideoHolder();}
        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder,int i){Object item=rows.get(i);if(holder instanceof VideoHolder)((VideoHolder)holder).bind((Video)item);else if(holder instanceof LibraryHolder)((LibraryHolder)holder).bind((BrowseSection)item);else ((SettingHolder)holder).bind((SettingsItem)item);}
        @Override public void onViewRecycled(RecyclerView.ViewHolder h){if(h instanceof VideoHolder)Glide.with(activity).clear(((VideoHolder)h).image);super.onViewRecycled(h);}
    }
    private final class SettingHolder extends RecyclerView.ViewHolder{final TextView label;SettingHolder(){super(MobileBrowseView.this.text("",17));label=(TextView)itemView;label.setPadding(dp(18),dp(18),dp(18),dp(18));label.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));}void bind(SettingsItem item){label.setText(item.title+"   ›");label.setOnClickListener(v->{if(item.onClick!=null)item.onClick.run();});}}
    private final class LibraryHolder extends RecyclerView.ViewHolder {
        final LinearLayout row; final TextView label; final FrameLayout badge;
        LibraryHolder(){super(new LinearLayout(activity));row=(LinearLayout)itemView;row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(16),dp(12),dp(16),dp(12));row.setLayoutParams(new RecyclerView.LayoutParams(-1,dp(76)));
            badge=new FrameLayout(activity);badge.setBackground(round(0xff303030,24));row.addView(badge,new LayoutParams(dp(48),dp(48)));
            label=text("",16);label.setPadding(dp(16),0,0,0);row.addView(label,new LayoutParams(0,-2,1));TextView arrow=text("›",26);row.addView(arrow,new LayoutParams(dp(28),-2));}
        void bind(BrowseSection section){label.setText(section.getTitle());badge.removeAllViews();String icon=section.getId()==MediaGroup.TYPE_HISTORY?"history":section.getId()==MediaGroup.TYPE_SETTINGS?"settings":"library";badge.addView(new MobileIcon(icon,false),new FrameLayout.LayoutParams(-1,-1));row.setOnClickListener(v->selectById(section.getId()));}
    }
    private final class VideoHolder extends RecyclerView.ViewHolder {
        final LinearLayout card;final ImageView image;final TextView headline,meta,duration,avatar;final MobileIcon options;final FrameLayout thumb;
        VideoHolder(){super(new LinearLayout(activity));card=(LinearLayout)itemView;card.setOrientation(VERTICAL);card.setPadding(0,0,0,dp(18));card.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));
            thumb=new FrameLayout(activity){@Override protected void onMeasure(int w,int h){int width=View.MeasureSpec.getSize(w);super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(Math.round(width*9f/16f),View.MeasureSpec.EXACTLY));}};
            thumb.setBackground(round(0xff202020,12));thumb.setClipToOutline(true);image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.CENTER_CROP);thumb.addView(image,new FrameLayout.LayoutParams(-1,-1));
            duration=text("",11);duration.setBackground(round(0xdd000000,5));duration.setPadding(dp(5),dp(2),dp(5),dp(2));FrameLayout.LayoutParams badge=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.RIGHT);badge.setMargins(0,0,dp(6),dp(6));thumb.addView(duration,badge);card.addView(thumb,new LayoutParams(-1,-2));
            LinearLayout detail=new LinearLayout(activity);detail.setGravity(Gravity.TOP);detail.setPadding(dp(12),dp(12),dp(4),0);
            avatar=text("",17);avatar.setGravity(Gravity.CENTER);avatar.setBackground(round(0xff303030,20));LayoutParams avatarParams=new LayoutParams(dp(40),dp(40));avatarParams.setMargins(0,0,dp(10),0);detail.addView(avatar,avatarParams);
            LinearLayout labels=new LinearLayout(activity);labels.setOrientation(VERTICAL);headline=text("",16);headline.setMaxLines(2);headline.setEllipsize(TextUtils.TruncateAt.END);meta=text("",12);meta.setTextColor(MUTED);meta.setMaxLines(2);meta.setPadding(0,dp(4),0,0);labels.addView(headline);labels.addView(meta);detail.addView(labels,new LayoutParams(0,-2,1));
            options=iconButton("more",local("Действия","Actions"));detail.addView(options,new LayoutParams(dp(48),dp(48)));card.addView(detail,new LayoutParams(-1,-2));}
        void bind(Video v){headline.setText(v.getTitle());meta.setText(v.getSecondTitle());String author=v.getAuthor();avatar.setText(TextUtils.isEmpty(author)?"?":new String(Character.toChars(author.codePointAt(0))).toUpperCase(Locale.getDefault()));duration.setText(v.badge);duration.setVisibility(TextUtils.isEmpty(v.badge)?GONE:VISIBLE);Glide.with(activity).load(v.getCardImageUrl()).centerCrop().into(image);card.setOnClickListener(w->click(v));thumb.setOnClickListener(w->click(v));card.setOnLongClickListener(w->{menu(v);return true;});options.setOnClickListener(w->menu(v));}
    }
    /** Small original vector glyphs, drawn at a consistent 24 dp size. */
    private final class MobileIcon extends View {
        private final String type;private final boolean active;private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        MobileIcon(String type,boolean active){super(activity);this.type=type;this.active=active;}
        private void path(Canvas c,float... xy){Path p=new Path();p.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);c.drawPath(p,pen);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float size=dp(type.equals("brand")?30:24);c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/24f,size/24f);pen.setColor(active?FG:0xffdddddd);pen.setStrokeWidth(1.8f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);pen.setStyle(Paint.Style.STROKE);
            switch(type){
                case "brand":pen.setStyle(Paint.Style.FILL);pen.setColor(0xffff0033);c.drawRoundRect(new RectF(1,4,23,20),5,5,pen);pen.setColor(FG);Path t=new Path();t.moveTo(10,8);t.lineTo(16,12);t.lineTo(10,16);t.close();c.drawPath(t,pen);break;
                case "search":c.drawCircle(10,10,6,pen);c.drawLine(14.5f,14.5f,21,21,pen);break;
                case "more":pen.setStyle(Paint.Style.FILL);for(int y=5;y<=19;y+=7)c.drawCircle(12,y,1.65f,pen);break;
                case "home":path(c,2,10,12,2,22,10);path(c,5,9,5,21,10,21,10,14,14,14,14,21,19,21,19,9);break;
                case "shorts":path(c,7,3,18,8,17,12,7,17,5,15,6,10,17,4,19,6);path(c,7,17,7,21,18,16,19,12);path(c,11,9,15,12,11,15,11,9);break;
                case "music":path(c,10,18,10,4,20,2,20,7,10,9);c.drawOval(new RectF(3,16,10,22),pen);break;
                case "subs":c.drawLine(6,3,18,3,pen);c.drawLine(4,6,20,6,pen);c.drawRoundRect(new RectF(2,9,22,21),2,2,pen);path(c,10,12,15,15,10,18,10,12);break;
                case "library":path(c,3,5,3,22,19,22);c.drawRoundRect(new RectF(6,2,22,19),2,2,pen);path(c,12,6,17,10.5f,12,15,12,6);break;
                case "history":c.drawArc(new RectF(3,3,21,21),-145,315,false,pen);path(c,2,4,2,10,8,10);path(c,12,6,12,12,16,14);break;
                case "settings":c.drawCircle(12,12,8,pen);c.drawCircle(12,12,3,pen);for(int i=0;i<8;i++){double a=i*Math.PI/4;c.drawLine(12+(float)Math.cos(a)*8,12+(float)Math.sin(a)*8,12+(float)Math.cos(a)*10.5f,12+(float)Math.sin(a)*10.5f,pen);}break;
            }c.restore();
        }
    }
}
