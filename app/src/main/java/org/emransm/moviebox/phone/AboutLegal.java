package org.emransm.moviebox.phone;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Offline project, privacy and library notices. This screen makes no service/media ownership claim. */
public final class AboutLegal {
    private AboutLegal() {}
    public static void show(Activity activity,int bg,int panel,int ink,int accent,int secondary){
        Dialog dialog=dialog(activity);LinearLayout body=body(activity,panel);
        TextView title=text(activity,"About MovieBox",23,ink);title.setTypeface(null,Typeface.BOLD);body.addView(title);
        TextView version=text(activity,"Version "+BuildConfig.VERSION_NAME+" \u00B7 build "+BuildConfig.VERSION_CODE,14,secondary);body.addView(version);
        body.addView(text(activity,"An independent Android app by Emran Hossain. Original project code is MIT licensed. Catalogue artwork, media and service branding belong to their respective owners.",14,ink));
        action(activity,body,"Privacy","How local data, services and updates work",()->document(activity,"Privacy","PRIVACY.txt",panel,ink,accent),ink,accent);
        action(activity,body,"Open-source licenses","Library versions and their license declarations",()->document(activity,"Open-source libraries","DEPENDENCIES.txt",panel,ink,accent),ink,accent);
        action(activity,body,"Apache License 2.0","Full license text",()->document(activity,"Apache License 2.0","APACHE-2.0.txt",panel,ink,accent),ink,accent);
        action(activity,body,"Google SDK license","Full Google Play services license terms",()->document(activity,"Google SDK license","GOOGLE-ANDROID-SDK-LICENSE.txt",panel,ink,accent),ink,accent);
        action(activity,body,"Protobuf license","Full BSD 3-Clause license",()->document(activity,"Protobuf license","PROTOBUF-BSD-3-CLAUSE.txt",panel,ink,accent),ink,accent);
        action(activity,body,"Project license","MIT license and its scope",()->document(activity,"Project license","PROJECT-MIT.txt",panel,ink,accent),ink,accent);
        action(activity,body,"Third-party notices","Authored code, content and branding",()->document(activity,"Third-party notices","THIRD-PARTY-NOTICES.txt",panel,ink,accent),ink,accent);
        action(activity,body,"Source code","View the public native Android project",()->open(activity,LegalLinks.SOURCE),ink,accent);
        action(activity,body,"Help and support","Installation and troubleshooting",()->open(activity,LegalLinks.SUPPORT),ink,accent);
        action(activity,body,"Report a problem","Include the version and steps; keep private data out",()->open(activity,LegalLinks.ISSUES),ink,accent);
        Button close=button(activity,"Done",accent);close.setOnClickListener(v->dialog.dismiss());body.addView(close);
        attach(activity,dialog,body,bg);
    }
    private static void document(Activity activity,String heading,String asset,int panel,int ink,int accent){
        String content;
        try(InputStream stream=activity.getAssets().open("licenses/"+asset);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[4096];int count;while((count=stream.read(buffer))!=-1){if(out.size()+count>256*1024)throw new java.io.IOException("Notice exceeds limit");out.write(buffer,0,count);}content=new String(out.toByteArray(),StandardCharsets.UTF_8);
        }catch(Exception missing){Toast.makeText(activity,"This notice could not be opened. Please try again.",Toast.LENGTH_LONG).show();return;}
        Dialog dialog=dialog(activity);LinearLayout body=body(activity,panel);TextView title=text(activity,heading,21,ink);title.setTypeface(null,Typeface.BOLD);body.addView(title);
        TextView copy=text(activity,content,14,ink);copy.setTextIsSelectable(true);body.addView(copy);
        Button close=button(activity,"Done",accent);close.setOnClickListener(v->dialog.dismiss());body.addView(close);attach(activity,dialog,body,panel);
    }
    private static void open(Activity activity,String url){
        if(!LegalLinks.allowed(url))return;
        try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(ActivityNotFoundException unavailable){Toast.makeText(activity,"No browser is available to open this link.",Toast.LENGTH_LONG).show();}
        catch(SecurityException unavailable){Toast.makeText(activity,"This device could not open the link.",Toast.LENGTH_LONG).show();}
    }
    private static Dialog dialog(Activity activity){Dialog dialog=new Dialog(activity);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);dialog.setCanceledOnTouchOutside(true);return dialog;}
    private static LinearLayout body(Activity activity,int color){LinearLayout body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(activity,20),dp(activity,20),dp(activity,20),dp(activity,12));GradientDrawable background=new GradientDrawable();background.setColor(color);background.setCornerRadius(dp(activity,18));body.setBackground(background);return body;}
    private static TextView text(Activity activity,String value,int size,int color){TextView text=new TextView(activity);text.setText(value);text.setTextSize(size);text.setTextColor(color);text.setPadding(0,0,0,dp(activity,12));text.setLineSpacing(dp(activity,3),1);return text;}
    private static Button button(Activity activity,String label,int accent){Button button=new Button(activity);button.setText(label);button.setAllCaps(false);button.setTextColor(accent);button.setMinHeight(dp(activity,48));button.setBackgroundColor(Color.TRANSPARENT);return button;}
    private static void action(Activity activity,LinearLayout body,String title,String detail,Runnable callback,int ink,int accent){Button row=button(activity,title,accent);row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);row.setPadding(0,0,0,0);row.setOnClickListener(v->callback.run());row.setContentDescription(title+", "+detail);body.addView(row,new LinearLayout.LayoutParams(-1,-2));TextView description=text(activity,detail,12,ink);description.setAlpha(.75f);body.addView(description);}
    private static void attach(Activity activity,Dialog dialog,LinearLayout body,int bg){ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(false);scroll.setBackgroundColor(bg);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body,new ViewGroup.LayoutParams(-1,-2));dialog.setContentView(scroll);dialog.show();Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawableResource(android.R.color.transparent);android.util.DisplayMetrics metrics=activity.getResources().getDisplayMetrics();window.setLayout(Math.min(dp(activity,480),metrics.widthPixels-dp(activity,32)),Math.min(dp(activity,720),Math.round(metrics.heightPixels*.86f)));}}
    private static int dp(Activity activity,int value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}
}
