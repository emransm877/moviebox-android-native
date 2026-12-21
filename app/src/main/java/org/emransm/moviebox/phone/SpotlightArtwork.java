package org.emransm.moviebox.phone;

import android.content.Context;
import android.graphics.*;
import android.widget.ImageView;

/** One complete image over a quiet color background, scrolling behind system icons. */
final class SpotlightArtwork extends ImageView {
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint backdrop=new Paint();
    private final Matrix transform=new Matrix();
    private Bitmap art;
    private int top=0xff101114,bottom=0xff101114;
    SpotlightArtwork(Context context){super(context);}
    @Override public void setImageDrawable(android.graphics.drawable.Drawable drawable){
        art=null;
        super.setImageDrawable(drawable);
    }
    @Override public void setImageBitmap(Bitmap bitmap){
        super.setImageBitmap(bitmap);
        art=bitmap;
        if(bitmap!=null&&!bitmap.isRecycled()){
            top=sample(bitmap,false);
            bottom=sample(bitmap,true);
        }
    }
    private static int sample(Bitmap bitmap,boolean lower){
        int red=0,green=0,blue=0;
        try{
            for(int y=0;y<4;y++)for(int x=0;x<12;x++){
                int px=Math.min(bitmap.getWidth()-1,(int)((x+.5f)*bitmap.getWidth()/12));
                int py=Math.min(bitmap.getHeight()-1,(int)(((lower?.75f:0)+(y+.5f)/16)*bitmap.getHeight()));
                int color=bitmap.getPixel(px,py);
                red+=Color.red(color);green+=Color.green(color);blue+=Color.blue(color);
            }
            return quiet(Color.rgb(red/48,green/48,blue/48));
        }catch(RuntimeException unavailable){return 0xff101114;}
    }
    private static int quiet(int color){
        int gray=(Color.red(color)+Color.green(color)+Color.blue(color))/3;
        return Color.rgb((Color.red(color)+gray)/6,(Color.green(color)+gray)/6,(Color.blue(color)+gray)/6);
    }
    @Override protected void onDraw(Canvas canvas){
        if(art==null||art.isRecycled()){super.onDraw(canvas);return;}
        float w=getWidth(),h=getHeight();
        backdrop.setShader(new LinearGradient(0,0,0,Math.max(1,h),top,bottom,Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,w,h,backdrop);
        float scale=Math.min(w/art.getWidth(),h/art.getHeight());
        transform.setScale(scale,scale);
        transform.postTranslate((w-scale*art.getWidth())*.5f,(h-scale*art.getHeight())*.72f);
        canvas.drawBitmap(art,transform,paint);
    }
}
