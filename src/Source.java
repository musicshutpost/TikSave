package io.musicshutpost.tiksave;

import java.io.*;
import java.net.*;
import org.json.*;

final class Source {
    final String video, normal, title;
    Source(JSONObject data) {
        normal = media(data.optString("play"));
        String hd = media(data.optString("hdplay"));
        video = hd.isEmpty() ? normal : hd;
        title = data.optString("title", "TikTok");
    }
    static String media(String url) {
        if (url.startsWith("/")) url = "https://www.tikwm.com" + url;
        try {
            URI u = new URI(url);
            String host = u.getHost();
            if ("https".equals(u.getScheme()) && host != null && u.getUserInfo()==null &&
                u.getPort()==-1 && host.matches("([a-zA-Z0-9-]+[.])*(tikwm|tiktokcdn(-us|-eu)?|tiktokv|tiktok|muscdn|byteoversea)[.]com"))
                return url;
        } catch (Exception ignored) {}
        return "";
    }
    static HttpURLConnection open(String url) throws IOException {
        for (int i=0; i<5; i++) {
            if (media(url).isEmpty()) throw new IOException("Invalid origin");
            HttpURLConnection c = (HttpURLConnection)new URL(url).openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(25000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36");
            int code = c.getResponseCode();
            if (code==200) return c;
            String next = c.getHeaderField("Location");
            c.disconnect();
            if (code<300 || code>=400 || next==null) throw new IOException("HTTP "+code);
            url = new URL(new URL(url),next).toString();
        }
        throw new IOException("Redirect limit");
    }
    static Source resolve(String link) throws Exception {
        HttpURLConnection c = open("https://www.tikwm.com/api/?url="+URLEncoder.encode(link,"UTF-8")+"&hd=1");
        try (InputStream in=c.getInputStream()) {
            ByteArrayOutputStream buf=new ByteArrayOutputStream();
            byte[] b=new byte[8192];
            for (int n;(n=in.read(b))!=-1;) {
                if (buf.size()+n>1048576) throw new IOException();
                buf.write(b,0,n);
            }
            JSONObject reply=new JSONObject(buf.toString("UTF-8"));
            if (reply.optInt("code",-1)!=0) throw new IOException();
            Source source=new Source(reply.getJSONObject("data"));
            if (source.video.isEmpty()) throw new IOException();
            return source;
        } finally { c.disconnect(); }
    }
}
