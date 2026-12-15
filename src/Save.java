package io.musicshutpost.tiksave;

import android.content.*;
import android.provider.MediaStore;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.function.Consumer;

final class Save {
    static void fetch(String url, File file, Consumer<String> progress) throws Exception {
        HttpURLConnection c=Source.open(url);
        try (InputStream in=c.getInputStream(); FileOutputStream out=new FileOutputStream(file)) {
            long length=c.getContentLengthLong(), total=0, last=0;
            byte[] buffer=new byte[65536];
            for (int n;(n=in.read(buffer))!=-1;) {
                total+=n;
                if (total>1024L*1024*1024 || Thread.interrupted()) throw new IOException();
                out.write(buffer,0,n);
                if (total-last>=262144) {
                    last=total;
                    progress.accept(length>0 ? "Загрузка  ·  "+total*100/length+"%" : "Загрузка  ·  "+total/1048576+" МБ");
                }
            }
            if (total<32 || (length>=0 && total!=length)) throw new IOException();
        } finally { c.disconnect(); }
        try (DataInputStream header=new DataInputStream(new FileInputStream(file))) {
            header.readInt();
            if (header.readInt()!=0x66747970) throw new IOException();
        }
    }
    static void audio(File video, File target) throws Exception {
        MediaExtractor reader=new MediaExtractor();
        try {
            reader.setDataSource(video.getPath());
            for(int i=0;i<reader.getTrackCount();i++) {
                MediaFormat format=reader.getTrackFormat(i);
                if (!"audio/mp4a-latm".equals(format.getString(MediaFormat.KEY_MIME))) continue;
                reader.selectTrack(i);
                MediaMuxer mux=new MediaMuxer(target.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                try {
                    int track=mux.addTrack(format);
                    mux.start();
                    ByteBuffer b=ByteBuffer.allocateDirect(1048576);
                    MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
                    while (reader.getSampleTime()>=0) {
                        b.clear();
                        int size=reader.readSampleData(b,0);
                        if (size<0) break;
                        info.set(0,size,reader.getSampleTime(),MediaCodec.BUFFER_FLAG_KEY_FRAME);
                        mux.writeSampleData(track,b,info);
                        reader.advance();
                    }
                    mux.stop();
                    return;
                } finally { mux.release(); }
            }
            throw new IOException("AAC missing");
        } finally { reader.release(); }
    }
    static Uri run(Context ctx, Source s, boolean sound, Consumer<String> status) throws Exception {
        File video=File.createTempFile("clip",".mp4",ctx.getCacheDir());
        File audio=new File(video.getPath()+".m4a");
        try {
            try { fetch(s.video,video,status); }
            catch(IOException e) {
                if(s.normal.isEmpty() || s.video.equals(s.normal)) throw e;
                fetch(s.normal,video,status);
            }
            if (sound) { status.accept("Извлекаю звук…"); audio(video,audio); }
            ContentResolver db=ctx.getContentResolver();
            ContentValues v=new ContentValues();
            v.put("_display_name","TikSave_"+System.currentTimeMillis()+(sound?".m4a":".mp4"));
            v.put("mime_type",sound?"audio/mp4":"video/mp4");
            v.put("relative_path",sound?"Music/TikSave":"Movies/TikSave");
            v.put("is_pending",1);
            Uri uri=db.insert(sound?MediaStore.Audio.Media.EXTERNAL_CONTENT_URI:MediaStore.Video.Media.EXTERNAL_CONTENT_URI,v);
            if (uri==null) throw new IOException();
            try {
                try(InputStream in=new FileInputStream(sound?audio:video); OutputStream out=db.openOutputStream(uri)) {
                    byte[] b=new byte[65536];
                    for(int n;(n=in.read(b))!=-1;) out.write(b,0,n);
                }
                v.clear();
                v.put("is_pending",0);
                if(db.update(uri,v,null,null)!=1) throw new IOException();
                return uri;
            } catch(Exception e) {
                db.delete(uri,null,null);
                throw e;
            }
        } finally { video.delete(); audio.delete(); }
    }
}
