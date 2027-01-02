#include <jni.h>
extern "C" JNIEXPORT jboolean JNICALL Java_NativeProbe_valid(JNIEnv* env, jclass, jstring str) {
    if (!str || env->GetStringLength(str)!=11) return JNI_FALSE;
    jchar chars[11]; env->GetStringRegion(str,0,11,chars);
    if(env->ExceptionCheck()) return JNI_FALSE;
    for(jchar ch:chars) {
        if (!((ch>='A'&&ch<='Z')||(ch>='a'&&ch<='z')||(ch>='0'&&ch<='9')||ch=='_'||ch=='-')) return JNI_FALSE;
    }
    return JNI_TRUE;
}
