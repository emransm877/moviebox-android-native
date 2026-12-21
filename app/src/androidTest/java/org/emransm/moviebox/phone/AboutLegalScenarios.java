package org.emransm.moviebox.phone;

import android.app.UiAutomation;
import android.graphics.Bitmap;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import static org.junit.Assert.*;

/** Real rendered Settings entry and offline dialogs; no external links or personal data exports. */
@RunWith(AndroidJUnit4.class)
public class AboutLegalScenarios {
    private UiAutomation automation(){return InstrumentationRegistry.getInstrumentation().getUiAutomation();}
    private AccessibilityNodeInfo visible(String text){AccessibilityNodeInfo root=automation().getRootInActiveWindow();if(root==null)return null;List<AccessibilityNodeInfo> matches=root.findAccessibilityNodeInfosByText(text);for(AccessibilityNodeInfo node:matches)if(node.isVisibleToUser()&&node.getText()!=null&&node.getText().toString().contains(text))return node;return null;}
    private AccessibilityNodeInfo awaitVisible(String text)throws Exception{long deadline=System.currentTimeMillis()+5000;do{AccessibilityNodeInfo node=visible(text);if(node!=null)return node;Thread.sleep(100);}while(System.currentTimeMillis()<deadline);return null;}
    private AccessibilityNodeInfo scrollable(AccessibilityNodeInfo node){if(node==null)return null;if(node.isScrollable())return node;for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo value=scrollable(node.getChild(i));if(value!=null)return value;}return null;}
    private void click(String text)throws Exception{for(int attempt=0;attempt<16;attempt++){AccessibilityNodeInfo node=visible(text);if(node!=null){while(node!=null&&!node.isClickable())node=node.getParent();assertNotNull("Clickable parent: "+text,node);assertTrue("Click "+text,node.performAction(AccessibilityNodeInfo.ACTION_CLICK));Thread.sleep(160);return;}AccessibilityNodeInfo scroll=scrollable(automation().getRootInActiveWindow());if(scroll!=null)scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);Thread.sleep(160);}fail("Visible control missing: "+text);}
    private void back()throws Exception{InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);Thread.sleep(160);}
    @Test public void settingsAboutEntryShowsVersionAndOfflineDocuments()throws Exception{
        try(ActivityScenario<PhoneActivity> scenario=ActivityScenario.launch(PhoneActivity.class)){
            PhoneMediaScenarios.main(scenario,activity->PhoneMediaScenarios.call(activity,"browse",new Class[]{String.class},"Settings"));
            click("About MovieBox");assertNotNull(awaitVisible("Version "+BuildConfig.VERSION_NAME));assertNotNull(awaitVisible("build "+BuildConfig.VERSION_CODE));
            Bitmap bitmap=automation().takeScreenshot();if(bitmap==null){android.os.ParcelFileDescriptor descriptor=automation().executeShellCommand("screencap -p");try(java.io.InputStream capture=new android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor)){bitmap=android.graphics.BitmapFactory.decodeStream(capture);}}assertNotNull("A real compositor screenshot is required",bitmap);File folder=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null),"legal-qa");assertTrue(folder.mkdirs()||folder.isDirectory());try(FileOutputStream output=new FileOutputStream(new File(folder,"about-"+BuildConfig.VERSION_NAME+".png"))){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,output));}bitmap.recycle();
            click("Privacy");assertNotNull("Bundled privacy text",awaitVisible("Lists, progress, settings"));back();
            click("Open-source licenses");assertNotNull(awaitVisible("Open-source libraries"));assertNotNull(awaitVisible("Google Play services"));back();
            click("Apache License 2.0");assertNotNull(awaitVisible("Version 2.0, January 2004"));back();
            click("Google SDK license");assertNotNull(awaitVisible("Android Software Development Kit"));back();
            click("Protobuf license");assertNotNull(awaitVisible("Redistribution and use"));back();
            click("Project license");assertNotNull(awaitVisible("MIT License"));assertNotNull(awaitVisible("Emran Hossain"));back();
            click("Third-party notices");assertNotNull(awaitVisible("Third-party notices"));back();
            // Done belongs to About after each nested document returns; screen is not replaced.
            click("Done");assertNull(visible("Version "+BuildConfig.VERSION_NAME));
        }
    }
}
