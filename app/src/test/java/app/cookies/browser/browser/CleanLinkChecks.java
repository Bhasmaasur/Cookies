package app.cookies.browser.browser;

import java.util.Objects;

public final class CleanLinkChecks {
    private static void check(String original, String expected) {
        String got = CleanLinks.alternative(original);
        if (!Objects.equals(got, expected)) throw new AssertionError(original + " became " + got);
    }
    public static void main(String[] args) {
        String u = "https://example.org/a";
        check(u+"?utm_source=news&id=12&FBCLID=abc#info",u+"?id=12#info");
        check(u+"?name=a%2Bb+c&gclid=x&name=two",u+"?name=a%2Bb+c&name=two");
        check(u+"?utm_medium=social#here",u+"#here");
        check(u+"?mc_eid=1",u);
        check(u+"?x=q%26a%3D1&utm_campaign=x",u+"?x=q%26a%3D1");
        check(u+"?ref=site",null);
        check(u+"?utm_medium=1&X-Amz-Signature=2",null);
        check(u+"?state=1&fbclid=2",null);
        check(u+"?utm_source=1&access_token=2",null);
        check(u+"#?utm_source=x",null);
        check("file:///a?gclid=2",null);
        check("https://user@example.com/a?gclid=1",null);
        check("not a url?utm_campaign=x",null);
        System.out.println("PASS 13 clean-link checks");
    }
}
