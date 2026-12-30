package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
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
    private boolean searching, destroyed;
    private String query = "";
    private static final int FG=Color.WHITE, MUTED=0xffaaaaaa, BG=0xff0f0f0f;

    MobileBrowseView(BrowseActivity activity) {
        super(activity); this.activity=activity;
        browse=BrowsePresenter.instance(activity);
        setOrientation(VERTICAL); setBackgroundColor(BG); setFitsSystemWindows(true);
        toolbar=new LinearLayout(activity); toolbar.setGravity(Gravity.CENTER_VERTICAL); toolbar.setPadding(dp(12),0,dp(8),0);
        TextView logo=text("▶",20); logo.setGravity(Gravity.CENTER); logo.setBackground(round(0xffff0033,8));
        toolbar.addView(logo,new LayoutParams(dp(32),dp(23)));
        title=text("TubeBridge",22); title.setTypeface(Typeface.DEFAULT,Typeface.BOLD); title.setPadding(dp(8),0,0,0); title.setSingleLine(true);
        toolbar.addView(title,new LayoutParams(0,dp(48),1)); title.setGravity(Gravity.CENTER_VERTICAL);
        TextView find=button("⌕",getContext().getString(R.string.title_search)); find.setTextSize(30); find.setOnClickListener(v -> openSearch()); toolbar.addView(find,new LayoutParams(dp(48),dp(48)));
        TextView more=button("⋮",local("Разделы","Sections")); more.setOnClickListener(v -> showSections(v)); toolbar.addView(more,new LayoutParams(dp(48),dp(48)));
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
        nav=new LinearLayout(activity); nav.setGravity(Gravity.CENTER); addView(nav,new LayoutParams(-1,dp(58))); rebuildNav();
        list.addOnScrollListener(new RecyclerView.OnScrollListener(){ @Override public void onScrolled(RecyclerView rv,int dx,int dy){
            if(dy<=0 || rows.isEmpty() || !rv.canScrollVertically(-1) || rv.canScrollVertically(1)) return;
            Object item=rows.get(rows.size()-1); if(!(item instanceof Video)) return;
            Video v=(Video)item; if(v.getGroup()==null || v.getGroup().getMediaGroup()==null) return;
            if(searching ? search==null||search.hasPendingActions() : browse.hasPendingActions()) return;
            if(requested.add(v)) { if(searching) search.onScrollEnd(v); else browse.onScrollEnd(v); }
        }});
    }
    void initialize(){browse.setView(this); browse.onViewInitialized();}
    void resume(){if(!destroyed && !searching) browse.onViewResumed();}
    void pause(){if(!destroyed && !searching) browse.onViewPaused();}
    void destroy(){destroyed=true; if(search!=null) search.onViewDestroyed(); browse.onViewDestroyed();}
    boolean back(){if(searching){ leaveSearch(); selectById(previous); return true;} return false;}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private String local(String ru,String en){return "ru".equals(Locale.getDefault().getLanguage())?ru:en;}
    private TextView text(String value,int sp){TextView t=new TextView(activity); t.setText(value); t.setTextSize(sp); t.setTextColor(FG); return t;}
    private TextView button(String value,String desc){TextView t=text(value,24); t.setGravity(Gravity.CENTER); t.setContentDescription(desc); t.setClickable(true); return t;}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;}
    private void rebuildNav(){nav.removeAllViews(); tab(MediaGroup.TYPE_HOME,R.drawable.icon_home,getContext().getString(R.string.header_home)); tab(MediaGroup.TYPE_SHORTS,R.drawable.icon_shorts,"Shorts"); tab(MediaGroup.TYPE_SUBSCRIPTIONS,R.drawable.icon_subscriptions,getContext().getString(R.string.header_subscriptions)); tab(MediaGroup.TYPE_HISTORY,R.drawable.icon_channels,local("Вы","You"));}
    private void tab(int id,int icon,String name){LinearLayout cell=new LinearLayout(activity);cell.setOrientation(VERTICAL);cell.setGravity(Gravity.CENTER);ImageView iv=new ImageView(activity);iv.setImageResource(icon);iv.setColorFilter(FG);cell.addView(iv,new LayoutParams(dp(24),dp(24)));TextView t=text(name,10); t.setGravity(Gravity.CENTER); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END);cell.addView(t,new LayoutParams(-1,dp(20)));cell.setAlpha(selected==id&&!searching?1f:0.68f);cell.setContentDescription(name);cell.setOnClickListener(v->{if(id==MediaGroup.TYPE_HISTORY)showProfile(v);else selectById(id);});nav.addView(cell,new LayoutParams(0,-1,1));}
    private void rebuildChips(){
        chips.removeAllViews();
        boolean visible=!searching&&(selected==MediaGroup.TYPE_HOME||selected==MediaGroup.TYPE_MUSIC||selected==MediaGroup.TYPE_GAMING||selected==MediaGroup.TYPE_LIVE||selected==MediaGroup.TYPE_TRENDING);
        chipScroller.setVisibility(visible?VISIBLE:GONE);if(!visible)return;
        for(int id:new int[]{MediaGroup.TYPE_HOME,MediaGroup.TYPE_MUSIC,MediaGroup.TYPE_LIVE,MediaGroup.TYPE_GAMING,MediaGroup.TYPE_TRENDING}){
            for(BrowseSection section:sections)if(section.getId()==id){
                TextView chip=text(id==MediaGroup.TYPE_HOME?local("Все","All"):section.getTitle(),14);
                chip.setGravity(Gravity.CENTER);chip.setPadding(dp(12),0,dp(12),0);chip.setTextColor(selected==id?Color.BLACK:FG);chip.setBackground(round(selected==id?FG:0xff282828,8));
                LayoutParams lp=new LayoutParams(-2,dp(32));lp.setMargins(0,0,dp(8),0);chips.addView(chip,lp);chip.setOnClickListener(v->selectById(id));break;
            }
        }
    }
    private void showProfile(View anchor){PopupMenu p=new PopupMenu(activity,anchor); for(BrowseSection s:sections)if(s.getId()==MediaGroup.TYPE_HISTORY||s.getId()==MediaGroup.TYPE_USER_PLAYLISTS||s.getId()==MediaGroup.TYPE_SETTINGS||s.getId()==MediaGroup.TYPE_CHANNEL_UPLOADS) p.getMenu().add(0,s.getId(),0,s.getTitle());p.setOnMenuItemClickListener(i->{selectById(i.getItemId());return true;});p.show();}
    private void showSections(View anchor){PopupMenu p=new PopupMenu(activity,anchor);for(BrowseSection s:sections)p.getMenu().add(0,s.getId(),0,s.getTitle());p.setOnMenuItemClickListener(i->{selectById(i.getItemId());return true;});p.show();}
    private void selectById(int id){for(int i=0;i<sections.size();i++)if(sections.get(i).getId()==id){selectSection(i,true);return;}if(!sections.isEmpty())selectSection(0,true);}
    private void openSearch(){if(!AccountsData.instance(activity).isPasswordAccepted())return; EditText field=new EditText(activity);field.setSingleLine(true);field.setText(query);field.setHint(R.string.title_search);field.setImeOptions(EditorInfo.IME_ACTION_SEARCH); AlertDialog dialog=new AlertDialog.Builder(activity).setTitle(R.string.title_search).setView(field).setPositiveButton(R.string.title_search,(d,w)->submit(field.getText().toString())).setNegativeButton(android.R.string.cancel,null).create();field.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEARCH){dialog.dismiss();submit(field.getText().toString());return true;}return false;});dialog.setOnShowListener(d->{field.requestFocus();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);});dialog.show();}
    private void submit(String value){value=value.trim();if(value.isEmpty()||destroyed||!AccountsData.instance(activity).isPasswordAccepted())return; if(!searching)previous=selected; searching=true;query=value;title.setText(query);resetRows();rebuildNav();rebuildChips();search=SearchPresenter.instance(activity);search.setView(this);search.onSearch(value);}
    private void leaveSearch(){if(!searching)return;searching=false;if(search!=null){search.disposeActions();search=null;}title.setText("TubeBridge");}
    private void resetRows(){rows.clear();requested.clear();adapter.notifyDataSetChanged();empty.setVisibility(GONE);empty.setOnClickListener(null);list.scrollToPosition(0);}
    @Override public void addSection(int index,BrowseSection section){if(section==null)return;sections.remove(section);sections.add(index<0?sections.size():Math.min(index,sections.size()),section);}
    @Override public void removeSection(BrowseSection section){sections.remove(section);}
    @Override public void removeAllSections(){sections.clear();}
    @Override public void selectSection(int index,boolean focus){if(destroyed||sections.isEmpty()||index<0)return;leaveSearch();BrowseSection s=sections.get(Math.min(index,sections.size()-1));selected=s.getId();title.setText(selected==MediaGroup.TYPE_HOME?"TubeBridge":s.getTitle());resetRows();rebuildNav();rebuildChips();browse.onSectionFocused(selected);}
    @Override public void updateSection(VideoGroup group){if(!searching)apply(group);}
    @Override public void updateSearch(VideoGroup group){if(searching)apply(group);}
    private void apply(VideoGroup g){if(destroyed||g==null)return; if(g.getAction()==VideoGroup.ACTION_REPLACE)resetRows(); List<Video> vs=g.getVideos();if(vs==null)return;int a=g.getAction();if(a==VideoGroup.ACTION_REMOVE||a==VideoGroup.ACTION_REMOVE_AUTHOR){for(int i=rows.size()-1;i>=0;i--)if(rows.get(i) instanceof Video){Video old=(Video)rows.get(i);for(Video v:vs)if(a==VideoGroup.ACTION_REMOVE?old.equals(v):old.channelId!=null&&old.channelId.equals(v.channelId)){rows.remove(i);break;}}}else if(a==VideoGroup.ACTION_SYNC){for(Video v:vs){int i=rows.indexOf(v);if(i>=0)rows.set(i,v);}}else{int at=0;for(Video v:vs){if(v==null||rows.contains(v))continue;if(a==VideoGroup.ACTION_PREPEND)rows.add(at++,v);else rows.add(v);}}adapter.notifyDataSetChanged();if(!rows.isEmpty())empty.setVisibility(GONE);}
    @Override public void updateSection(SettingsGroup g){if(searching||destroyed||g==null)return;resetRows();if(g.getItems()!=null)rows.addAll(g.getItems());adapter.notifyDataSetChanged();}
    @Override public void clearSection(BrowseSection s){if(!searching)resetRows();}
    @Override public void selectSectionItem(int index){if(index>=0&&index<rows.size())list.scrollToPosition(index);}
    @Override public void selectSectionItem(Video item){int i=rows.indexOf(item);if(i>=0)list.scrollToPosition(i);}
    @Override public void showError(ErrorFragmentData d){if(destroyed||searching||d==null)return;empty.setText(d.getMessage()+"\n\n"+d.getActionText());empty.setVisibility(VISIBLE);empty.setOnClickListener(v->d.onAction());}
    @Override public void showProgressBar(boolean show){if(!destroyed){progress.setVisibility(show?VISIBLE:INVISIBLE);if(!show&&searching&&rows.isEmpty()){empty.setText(local("Нет результатов","No results"));empty.setVisibility(VISIBLE);}}}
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
        @Override public int getItemViewType(int i){return rows.get(i) instanceof SettingsItem?1:0;}
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent,int type){return type==1?new SettingHolder():new VideoHolder();}
        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder,int i){Object item=rows.get(i);if(holder instanceof VideoHolder)((VideoHolder)holder).bind((Video)item);else ((SettingHolder)holder).bind((SettingsItem)item);}
        @Override public void onViewRecycled(RecyclerView.ViewHolder h){if(h instanceof VideoHolder)Glide.with(activity).clear(((VideoHolder)h).image);super.onViewRecycled(h);}
    }
    private final class SettingHolder extends RecyclerView.ViewHolder{final TextView label;SettingHolder(){super(MobileBrowseView.this.text("",17));label=(TextView)itemView;label.setPadding(dp(18),dp(18),dp(18),dp(18));label.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));}void bind(SettingsItem item){label.setText(item.title+"   ›");label.setOnClickListener(v->{if(item.onClick!=null)item.onClick.run();});}}
    private final class VideoHolder extends RecyclerView.ViewHolder{final LinearLayout card;final ImageView image;final TextView headline,meta,duration,options;final FrameLayout thumb;VideoHolder(){super(new LinearLayout(activity));card=(LinearLayout)itemView;card.setOrientation(VERTICAL);card.setPadding(0,0,0,dp(12));card.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));thumb=new FrameLayout(activity){@Override protected void onMeasure(int w,int h){int width=View.MeasureSpec.getSize(w);super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(Math.round(width*9f/16f),View.MeasureSpec.EXACTLY));}};thumb.setBackgroundColor(0xff282828);image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.CENTER_CROP);thumb.addView(image,new FrameLayout.LayoutParams(-1,-1));duration=text("",11);duration.setBackground(round(0xdd000000,4));duration.setPadding(dp(4),dp(2),dp(4),dp(2));FrameLayout.LayoutParams badge=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.RIGHT);badge.setMargins(0,0,dp(7),dp(7));thumb.addView(duration,badge);card.addView(thumb,new LayoutParams(-1,-2));LinearLayout detail=new LinearLayout(activity);detail.setGravity(Gravity.TOP);detail.setPadding(dp(12),dp(10),dp(4),0);LinearLayout labels=new LinearLayout(activity);labels.setOrientation(VERTICAL);headline=text("",15);headline.setMaxLines(2);headline.setEllipsize(TextUtils.TruncateAt.END);meta=text("",12);meta.setTextColor(MUTED);meta.setMaxLines(2);meta.setPadding(0,dp(4),0,0);labels.addView(headline);labels.addView(meta);detail.addView(labels,new LayoutParams(0,-2,1));options=button("⋮",local("Действия","Actions"));detail.addView(options,new LayoutParams(dp(40),dp(40)));card.addView(detail,new LayoutParams(-1,-2));}
        void bind(Video v){headline.setText(v.getTitle());meta.setText(v.getSecondTitle());duration.setText(v.badge);duration.setVisibility(TextUtils.isEmpty(v.badge)?GONE:VISIBLE);Glide.with(activity).load(v.getCardImageUrl()).centerCrop().into(image);card.setOnClickListener(w->click(v));thumb.setOnClickListener(w->click(v));card.setOnLongClickListener(w->{menu(v);return true;});options.setOnClickListener(w->menu(v));}
    }
}
