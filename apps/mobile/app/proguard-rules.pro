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

# A stack trace of a minified build is unreadable without them: line numbers are kept, and the name of the source file
# is hidden (R8 replaces it with "SourceFile").
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ── kotlinx.serialization ───────────────────────────────────────────────────
# Navigation finds the serializer of a typed route by reflection, with KClass.serializer(), and so does
# serializer<T>() for a type it cannot see at compile time: through INSTANCE.serializer() for an object, through
# Companion.serializer(...) for a class, an enum or a sealed class. The rules that kotlinx.serialization bundles keep
# these members only when R8 sees them used: a route object that nothing navigates to keeps no INSTANCE, R8 strips its
# serializer() and turns the class into a holder of unrelated fields, and the whole graph fails to build in release,
# with "Serializer for class ... is not found". The debug build, unminified, never shows it.
# Hence every @Serializable class of the app and of the generated client (com.novelrealm.client) keeps these members,
# under their own names, whether R8 sees them used or not.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keep @kotlinx.serialization.Serializable class com.novelrealm.** {
    public static ** INSTANCE;
    static ** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class com.novelrealm.**
-keepclassmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

# Navigation 2.8 finds the class of an enum argument of a route by the name its serializer gives, with Class.forName:
# a renamed enum fails the graph in release only. Every enum of the app and of the client keeps its name.
-keepnames enum com.novelrealm.**

# ── Retrofit ────────────────────────────────────────────────────────────────
# Retrofit reads the return type of each API method by reflection on its generic signature: without it, Retrofit no
# longer knows what to deserialize.
-keepattributes Signature, Exceptions
