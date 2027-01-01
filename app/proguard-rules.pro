# مفيش تحسين (أسرع في البناء)، بس تصغير وتغيير أسماء
-dontoptimize
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlinx.**
# موديلات البيانات بتتحول من/لـJSON بالاسم
-keep class me.skepr.masrofy.data.** { *; }
