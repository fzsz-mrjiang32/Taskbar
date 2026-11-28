# Add project specific ProGuard rules here

-keepattributes LineNumberTable,SourceFile

-applymapping mapping.txt

-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
}

-dontwarn java.lang.invoke.*

-keep class **.R$string

-keepclassmembers class **.R$bool {
    <fields>;
}

-keepclassmembers class **.R$integer {
    <fields>;
}

# Shizuku：Provider 由系统按清单实例化，权限回调通过 binder 跨进程触发，
# 混淆掉实现类会导致授权按钮「点了没反应」。
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**
