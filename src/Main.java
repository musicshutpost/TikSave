package io.musicshutpost.tiksave;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import org.json.JSONArray;
import java.util.concurrent.*;

public class Main extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private LinearLayout layout, actions, history;
    private EditText input;
    private TextView status, title;
    private Button search, paste;
    private Source source;
    private static final int RED=0xffff594f, PANEL=0xff232427, WHITE=0xfff5f5f2, MUTED=0xffb9babe;
    private int dp(int n){ return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color) {
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(20));
        return g;
    }
    private <T extends View> T add(LinearLayout parent,T view,int margin) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(margin);
        parent.addView(view,p);
        return view;
    }
    private TextView label(String s,int size,int color,int margin) {
        TextView t=add(layout,new TextView(this),margin);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }
    private Button button(LinearLayout parent,String s,int color,Runnable run) {
        Button b=add(parent,new Button(this),10);
        b.setAllCaps(false);
        b.setText(s);
        b.setTextSize(16);
        b.setMinHeight(dp(54));
        b.setBackground(shape(color));
        b.setTextColor(color==PANEL?WHITE:Color.BLACK);
        b.setOnClickListener(v->run.run());
        return b;
    }
    private LinearLayout group() {
        LinearLayout g=add(layout,new LinearLayout(this),0);
        g.setOrientation(LinearLayout.VERTICAL);
        return g;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(0xff101113);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            Insets a=i.getSystemWindowInsets();
            v.setPadding(a.left,a.top,a.right,a.bottom);
            return i;
        });
        layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22),dp(24),dp(22),dp(36));
        scroll.addView(layout);
        setContentView(scroll);
        label("●  ●  ●     /     01",13,RED,0).setTypeface(Typeface.MONOSPACE);
        label("TikSave",46,WHITE,6).setTypeface(Typeface.DEFAULT_BOLD);
        label("Ссылка на видео TikTok",17,WHITE,26);
        input=add(layout,new EditText(this),12);
        input.setHint("https://vm.tiktok.com/…");
        input.setHintTextColor(MUTED);
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        input.setBackground(shape(PANEL));
        input.setPadding(dp(16),dp(18),dp(16),dp(18));
        input.setTextColor(WHITE);
        paste=button(layout,"Вставить из буфера",PANEL,()->{
            ClipData data=getSystemService(android.content.ClipboardManager.class).getPrimaryClip();
            if(data!=null && data.getItemCount()>0 && data.getItemAt(0).getText()!=null)
                input.setText(data.getItemAt(0).getText());
            else status.setText("В буфере нет текста");
        });
        search=button(layout,"Найти видео   →",RED,this::find);
        label("По кнопке «Найти видео» ссылка отправится сервису TikWM. Сохраняй только ролики, на которые у тебя есть права.",13,MUTED,12);
        status=label("",15,RED,14);
        title=label("",16,WHITE,4);
        title.setMaxLines(3);
        actions=group();
        button(actions,"▷   Предпросмотр",PANEL,this::preview);
        button(actions,"↓   Видео без водяного знака",WHITE,()->download(false));
        button(actions,"↓   Только звук  ·  M4A",PANEL,()->download(true));
        actions.setVisibility(View.GONE);
        label("Последние загрузки",20,WHITE,28).setTypeface(Typeface.DEFAULT_BOLD);
        history=group();
        showHistory();
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){
                source=null;
                actions.setVisibility(View.GONE);
                title.setText("");
                status.setText("");
            }
        });
        if(Intent.ACTION_SEND.equals(getIntent().getAction()))
            input.setText(getIntent().getStringExtra(Intent.EXTRA_TEXT));
    }
    private void busy(boolean active) {
        input.setEnabled(!active);
        paste.setEnabled(!active);
        search.setEnabled(!active);
        search.setAlpha(active?.45f:1f);
        actions.setVisibility(active || source==null ? View.GONE : View.VISIBLE);
    }
    private void find() {
        String url=Links.extract(input.getText().toString());
        if(url.isEmpty()){status.setText("Нужна HTTPS-ссылка на видео TikTok");return;}
        input.setText(url);
        busy(true);
        status.setText("Ищу видео…");
        worker.execute(()->{
            try {
                Source result=Source.resolve(url);
                runOnUiThread(()->{
                    source=result;
                    title.setText(result.title);
                    status.setText("Видео найдено");
                    busy(false);
                });
            } catch(Exception e) {
                runOnUiThread(()->{status.setText("Видео недоступно. Проверь ссылку или повтори позже.");busy(false);});
            }
        });
    }
    private void preview() {
        VideoView player=new VideoView(this);
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        FrameLayout box=new FrameLayout(this);
        box.addView(player,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        Button close=new Button(this);
        close.setText("Закрыть");
        close.setOnClickListener(v->dialog.dismiss());
        box.addView(close,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END));
        dialog.setContentView(box);
        dialog.setOnDismissListener(d->player.stopPlayback());
        dialog.show();
        player.setMediaController(new MediaController(this));
        player.setOnErrorListener((p,a,b)->{dialog.dismiss();status.setText("Предпросмотр недоступен");return true;});
        player.setVideoURI(Uri.parse(source.normal.isEmpty()?source.video:source.normal));
        player.start();
    }
    private void download(boolean sound) {
        busy(true);
        status.setText("Загрузка…");
        Source item=source;
        worker.execute(()->{
            try {
                Uri uri=Save.run(this,item,sound,msg->runOnUiThread(()->status.setText(msg)));
                runOnUiThread(()->{
                    JSONArray list=new JSONArray().put(new JSONArray().put(uri.toString()).put(sound).put(item.title));
                    JSONArray old=recent();
                    for(int i=0;i<Math.min(old.length(),9);i++) list.put(old.opt(i));
                    getPreferences(0).edit().putString("recent",list.toString()).apply();
                    showHistory();
                    status.setText(sound?"Сохранено в Music/TikSave":"Сохранено в Movies/TikSave");
                    busy(false);
                });
            } catch(Exception e) {
                runOnUiThread(()->{status.setText("Не удалось сохранить. Проверь сеть, свободное место и доступность ролика.");busy(false);});
            }
        });
    }
    private JSONArray recent(){
        try{return new JSONArray(getPreferences(0).getString("recent","[]"));}
        catch(Exception e){return new JSONArray();}
    }
    private void showHistory(){
        history.removeAllViews();
        JSONArray arr=recent();
        if(arr.length()==0){
            TextView empty=add(history,new TextView(this),12);
            empty.setText("Здесь появятся сохранённые файлы");
            empty.setTextColor(MUTED);
            return;
        }
        for(int i=0;i<arr.length();i++){
            JSONArray row=arr.optJSONArray(i);
            boolean audio=row.optBoolean(1);
            Button b=button(history,(audio?"M4A":"MP4")+"   /   "+row.optString(2),PANEL,()->{
                try{
                    startActivity(new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(Uri.parse(row.optString(0)),audio?"audio/mp4":"video/mp4")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                }catch(Exception e){status.setText("Нет файла или подходящего проигрывателя");}
            });
            b.setSingleLine();
            b.setEllipsize(TextUtils.TruncateAt.END);
        }
        button(history,"Очистить историю",PANEL,()->{
            getPreferences(0).edit().clear().apply();
            showHistory();
        });
    }
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
