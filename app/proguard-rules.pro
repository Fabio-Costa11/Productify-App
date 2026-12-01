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

# Hilt rules
-keep class dagger.hilt.internal.aggregatedroot.codegen.* {
    <init>();
}
-keep class *..HiltComponents_*.class {
    *;
}
-keep class *..*_HiltModules_*.class {
    *;
}
-keep class *..*_HiltModules.class {
    *;
}
-keep class *..*_HiltModule.class {
    *;
}
-keep class *..*_Injector.class {
    *;
}
-keep class *..*_Provide.class {
    *;
}
-keep class *..*_Binds.class {
    *;
}

# Gson rules (para os TypeConverters de Room)
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class com.google.gson.stream.** { *; }
-keep class com.google.gson.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-keep class sun.misc.Unsafe { *; }

# Keep model classes used by Room/Gson
-keepclassmembers class com.fjvc.productify.** {
  <fields>;
  <init>(...);
}
