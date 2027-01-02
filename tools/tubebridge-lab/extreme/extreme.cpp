#include <jni.h>
#include <cstdint>
#include <cstddef>
using std::size_t;
static bool allowed(unsigned c) { return (c>='A'&&c<='Z')||(c>='a'&&c<='z')||(c>='0'&&c<='9')||c=='_'||c=='-'; }
#ifdef WITH_RUST
extern "C" bool rust_valid(const uint16_t*, size_t);
extern "C" int32_t rust_batch(const uint8_t*, size_t);
#endif
static jboolean single(JNIEnv* env,jstring s,bool rust) {
    if(!s||env->GetStringLength(s)!=11)return JNI_FALSE;
    jchar a[11];env->GetStringRegion(s,0,11,a);if(env->ExceptionCheck())return JNI_FALSE;
#ifdef WITH_RUST
    if(rust)return rust_valid(a,11)?JNI_TRUE:JNI_FALSE;
#endif
    for(auto c:a)if(!allowed(c))return JNI_FALSE;return JNI_TRUE;
}
static jint batch(JNIEnv* env,jbyteArray a,bool rust) {
    if(!a)return -1;jsize size=env->GetArrayLength(a);if(size%11)return -1;
    jbyte* p=env->GetByteArrayElements(a,nullptr);if(!p)return -1;int n=0;
#ifdef WITH_RUST
    if(rust)n=rust_batch(reinterpret_cast<const uint8_t*>(p),size);else
#endif
    for(int i=0;i<size;i+=11){bool ok=true;for(int j=0;j<11;j++)if(!allowed(static_cast<unsigned char>(p[i+j]))){ok=false;break;}if(ok)n++;}
    env->ReleaseByteArrayElements(a,p,JNI_ABORT);return n;
}
extern "C" JNIEXPORT jboolean JNICALL Java_ExtremeBench_cppValid(JNIEnv* e,jclass,jstring s){return single(e,s,false);}
extern "C" JNIEXPORT jint JNICALL Java_ExtremeBench_cppBatch(JNIEnv* e,jclass,jbyteArray a){return batch(e,a,false);}
#ifdef WITH_RUST
extern "C" JNIEXPORT jboolean JNICALL Java_ExtremeBench_rustValid(JNIEnv* e,jclass,jstring s){return single(e,s,true);}
extern "C" JNIEXPORT jint JNICALL Java_ExtremeBench_rustBatch(JNIEnv* e,jclass,jbyteArray a){return batch(e,a,true);}
#endif
