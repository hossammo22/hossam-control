// Hossam Control: replacement for IRremoteESP8266's unit-test IRsend.
// When the library is compiled with UNIT_TEST, every protocol class owns an
// IRsendTest. This version records the generated mark/space timings into a
// global buffer, so the real library code produces the IR pattern that the
// Android ConsumerIrManager then transmits.
#ifndef HC_IRSEND_TEST_H_
#define HC_IRSEND_TEST_H_

#define __STDC_LIMIT_MACROS
#include <stdint.h>
#include <string>
#include <vector>
#include "IRrecv.h"
#include "IRsend.h"
#include "IRtimer.h"

namespace hc {
inline std::vector<uint32_t> &out() {
  static std::vector<uint32_t> v;
  return v;
}
inline uint32_t &freq() {
  static uint32_t f = 0;
  return f;
}
inline bool &lastMark() {
  static bool b = false;
  return b;
}
inline void reset() {
  out().clear();
  freq() = 0;
  lastMark() = false;
}
}  // namespace hc

class IRsendTest : public IRsend {
 public:
  decode_results capture;

  explicit IRsendTest(uint16_t x, bool i = false, bool j = true)
      : IRsend(x, i, j) {}

  void makeDecodeResult(uint16_t offset = 0) { (void)offset; }
  std::string outputStr() { return ""; }
  void reset() {}

  uint16_t mark(uint16_t usec) {
    IRtimer::add(usec);
    if (usec == 0) return 0;
    if (hc::freq() == 0) hc::freq() = _freq_unittest;
    std::vector<uint32_t> &o = hc::out();
    if (!o.empty() && hc::lastMark())
      o.back() += usec;
    else
      o.push_back(usec);
    hc::lastMark() = true;
    return 0;
  }

  void space(uint32_t usec) {
    IRtimer::add(usec);
    if (usec == 0) return;
    std::vector<uint32_t> &o = hc::out();
    if (o.empty()) return;  // a pattern must start with a mark
    if (!hc::lastMark())
      o.back() += usec;
    else
      o.push_back(usec);
    hc::lastMark() = false;
  }
};

#endif  // HC_IRSEND_TEST_H_
