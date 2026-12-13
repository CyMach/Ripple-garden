# Ripple Garden R8 / ProGuard Hardening Rules
# Protects proprietary game engine, level vault, and audio synthesis logic in release builds.

# Flatten internal package hierarchy into a single obfuscated namespace
-repackageclasses 'o'
-allowaccessmodification
-mergeinterfacesaggressively

# Mask original Kotlin source file names in release binaries
-renamesourcefileattribute SourceFile

# Retain only attributes required for Play Console crash symbolication and Compose/DataStore/Billing
# (Strips LocalVariableTable, LocalVariableTypeTable, MethodParameters, SourceDebugExtension)
-keepattributes LineNumberTable,Signature,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault

# Strip verbose, debug, info, and warning logs from release binaries
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# Strip Kotlin compiler-inserted null-check parameter name strings from DEX bytecode
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
    public static void checkExpressionValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkReturnedValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkFieldIsNotNull(java.lang.Object, java.lang.String);
}

# Preserve Google Play Billing Library binder interfaces
-keep class com.android.vending.billing.** { *; }
-keep class com.android.billingclient.api.** { *; }

# Keep Jetpack DataStore Preferences internal protobuf classes safe
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Preserve Compose ViewModel constructors used by ViewModelProvider
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

