# NewPipeExtractor discovers some classes and JSON models reflectively through
# its extractor services; keep the library intact under R8.
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class com.grack.nanojson.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
-dontwarn org.schabi.newpipe.extractor.**
-dontwarn com.grack.nanojson.**
# Rhino (used by NewPipeExtractor) references desktop-only java.beans classes.
-dontwarn java.beans.BeanDescriptor
-dontwarn java.beans.BeanInfo
-dontwarn java.beans.IntrospectionException
-dontwarn java.beans.Introspector
-dontwarn java.beans.PropertyDescriptor
