// JNI bridge: builds A/C IR patterns with IRremoteESP8266's IRac.
#include <jni.h>
#include <vector>
#include "IRac.h"
#include "IRsend_test.h"

// state array layout (shared with Java AcState.toArray()):
// 0 power, 1 mode(stdAc opmode), 2 temp*10, 3 fan(stdAc fanspeed),
// 4 swingv(stdAc swingv), 5 turbo, 6 light, 7 econo, 8 quiet, 9 clean,
// 10 beep, 11 sleep(-1 off / minutes), 12 swingh(stdAc swingh)
static void fill(stdAc::state_t *s, int proto, int model, const jint *a, int n) {
  s->protocol = (decode_type_t)proto;
  s->model = (int16_t)model;
  s->power = n > 0 && a[0] != 0;
  s->mode = (stdAc::opmode_t)(n > 1 ? a[1] : 1);
  s->degrees = n > 2 ? a[2] / 10.0f : 24.0f;
  s->celsius = true;
  s->fanspeed = (stdAc::fanspeed_t)(n > 3 ? a[3] : 0);
  s->swingv = (stdAc::swingv_t)(n > 4 ? a[4] : -1);
  s->turbo = n > 5 && a[5] != 0;
  s->light = n > 6 && a[6] != 0;
  s->econo = n > 7 && a[7] != 0;
  s->quiet = n > 8 && a[8] != 0;
  s->clean = n > 9 && a[9] != 0;
  s->beep = n > 10 && a[10] != 0;
  s->sleep = (int16_t)(n > 11 ? a[11] : -1);
  s->swingh = (stdAc::swingh_t)(n > 12 ? a[12] : -1);
  s->filter = false;
  s->clock = -1;
}

extern "C" JNIEXPORT jintArray JNICALL
Java_com_hossam_control_IrNative_acCode(JNIEnv *env, jclass, jint proto,
                                        jint model, jintArray cur,
                                        jintArray prev) {
  jint *c = env->GetIntArrayElements(cur, nullptr);
  int cn = env->GetArrayLength(cur);
  stdAc::state_t desired, previous;
  fill(&desired, proto, model, c, cn);
  env->ReleaseIntArrayElements(cur, c, JNI_ABORT);
  bool hasPrev = prev != nullptr;
  if (hasPrev) {
    jint *p = env->GetIntArrayElements(prev, nullptr);
    int pn = env->GetArrayLength(prev);
    fill(&previous, proto, model, p, pn);
    env->ReleaseIntArrayElements(prev, p, JNI_ABORT);
  }
  hc::reset();
  IRac ac(0);
  bool ok = false;
  if (IRac::isProtocolSupported((decode_type_t)proto))
    ok = ac.sendAc(desired, hasPrev ? &previous : nullptr);
  std::vector<uint32_t> &o = hc::out();
  if (!ok || o.empty()) return env->NewIntArray(0);
  jintArray res = env->NewIntArray((jsize)(o.size() + 1));
  std::vector<jint> buf(o.size() + 1);
  buf[0] = (jint)(hc::freq() ? hc::freq() : 38000);
  for (size_t i = 0; i < o.size(); i++) buf[i + 1] = (jint)o[i];
  env->SetIntArrayRegion(res, 0, (jsize)buf.size(), buf.data());
  return res;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_hossam_control_IrNative_isSupported(JNIEnv *, jclass, jint proto) {
  return IRac::isProtocolSupported((decode_type_t)proto);
}
