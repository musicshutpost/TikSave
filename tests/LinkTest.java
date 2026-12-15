package io.musicshutpost.tiksave;

public class LinkTest {
    public static void main(String[] args) {
        for(String url:new String[]{"https://vm.tiktok.com/ZM23/", "https://vt.tiktok.com/AA1",
                "https://www.tiktok.com/@scout2015/video/6718335390845095173", "https://www.tiktok.com/t/XYZ/"}) {
            if(!Links.extract("Смотри "+url+"?tracking=123").equals(url)) throw new AssertionError(url);
        }
        for(String bad:new String[]{"https://tiktok.com.evil.test/@x/video/123",
                "https://vm.tiktok.com@evil.test/hi", "http://vt.tiktok.com/a", "https://www.tiktok.com/@x"})
            if(!Links.extract(bad).isEmpty()) throw new AssertionError(bad);
        System.out.println("8 link checks passed");
    }
}
