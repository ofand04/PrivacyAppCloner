# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

-keep class com.ofand04.virtualandroid.engine.** {*; }
-keep class com.ofand04.virtualandroid.jnihook.** {*; }
-keep class mirror.** {*; }
-keep class android.** {*; }
-keep class com.android.** {*; }

-keep class com.ofand04.virtualandroid.reflection.** {*; }
-keep @com.ofand04.virtualandroid.reflection.annotation.BClass class * {*;}
-keep @com.ofand04.virtualandroid.reflection.annotation.BClassName class * {*;}
-keep @com.ofand04.virtualandroid.reflection.annotation.BClassNameNotProcess class * {*;}
-keepclasseswithmembernames class * {
    @com.ofand04.virtualandroid.reflection.annotation.BField.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BFieldNotProcess.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BFieldSetNotProcess.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BFieldCheckNotProcess.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BMethod.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BStaticField.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BStaticMethod.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BMethodCheckNotProcess.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BConstructor.* <methods>;
    @com.ofand04.virtualandroid.reflection.annotation.BConstructorNotProcess.* <methods>;
}