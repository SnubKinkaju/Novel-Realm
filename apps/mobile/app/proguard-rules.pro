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

# Une trace d'un build minifié est illisible sans ça : on garde les numéros de ligne,
# et on masque le nom du fichier d'origine (R8 le remplace par « SourceFile »).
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
# Le type de retour de chaque méthode d'API est lu par réflexion sur la signature
# générique : sans elle, Retrofit ne sait plus quoi désérialiser.
-keepattributes Signature, Exceptions

# ── Annotations absentes à l'exécution ──────────────────────────────────────
# Tink — le moteur de chiffrement derrière EncryptedSharedPreferences, donc
# derrière notre TokenStorage — référence des annotations d'ErrorProne qui
# n'existent qu'à la COMPILATION et ne sont pas embarquées dans l'APK. R8 le
# signale, et refuse de terminer.
#
# `-dontwarn` est la bonne réponse ici, pas `-keep` : on ne demande pas de
# conserver ces classes (elles n'existent pas), on dit que leur absence est
# attendue. Rien n'y fait appel à l'exécution.
#
# Liste produite par AGP lui-même, à relire si d'autres apparaissent un jour :
#   app/build/outputs/mapping/release/missing_rules.txt
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi