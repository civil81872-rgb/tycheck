/*
 * 안전체크 자동 입력 스크립트
 *  1) 언어 선택 화면이면 → '한국어' 선택 후 '확인'
 *  2) 입력 화면이면 → 저장된 개인정보를 빈칸에 채움
 *  3) 제출/서명/체크 항목은 절대 누르지 않음 → 근로자가 직접 확인·제출
 *
 *  ※ 실제 화면을 보고 FIELD_RULES 의 키워드만 맞추면 됩니다.
 */
(function (P) {
  if (window.__tyAutofill) { window.__tyAutofill.run(); return; }

  var FIELD_RULES = [
    { key: 'name',    words: ['성명', '이름', 'name'] },
    { key: 'birth',   words: ['생년월일', '생일', 'birth'] },
    { key: 'phone',   words: ['휴대폰', '핸드폰', '휴대전화', '연락처', '전화', 'phone', 'mobile', 'tel'] },
    { key: 'company', words: ['소속', '협력사', '협력업체', '업체', '회사', 'company'] },
    { key: 'job',     words: ['직종', '공종', '직무', '직책', 'job'] }
  ];
  var EXPIRED_WORDS = ['유효기간이 지났', '만료된', '만료되었', '유효하지 않은'];

  var langDone = false;
  var filledKeys = {};

  function app() { return window.TYApp; }
  function report(msg, done) { try { app() && app().status(msg, !!done); } catch (e) {} }
  function text(el) { return ((el && (el.innerText || el.textContent)) || '').replace(/\s+/g, ' ').trim(); }
  function visible(el) {
    if (!el || !el.getBoundingClientRect) return false;
    var r = el.getBoundingClientRect();
    var s = window.getComputedStyle ? getComputedStyle(el) : null;
    if (s && (s.display === 'none' || s.visibility === 'hidden')) return false;
    return r.width > 0 || r.height > 0 || el.offsetParent !== null || el.type === 'radio';
  }

  function textInputs() {
    return Array.prototype.filter.call(
      document.querySelectorAll('input, select, textarea'),
      function (el) {
        var t = (el.getAttribute('type') || 'text').toLowerCase();
        if (el.tagName === 'INPUT' && ['text', 'tel', 'number', 'date', 'search', 'email'].indexOf(t) < 0) return false;
        return !el.disabled && !el.readOnly && visible(el);
      });
  }

  /* 가장 안쪽(자식에 같은 글자가 없는) 요소 중 글자가 일치하는 것 */
  function findLeaf(match) {
    var all = document.querySelectorAll('body *');
    var best = null;
    for (var i = 0; i < all.length; i++) {
      var el = all[i];
      if (el.tagName === 'SCRIPT' || el.tagName === 'STYLE') continue;
      var t = text(el) || el.getAttribute('alt') || el.value || '';
      if (match(t.trim()) && visible(el)) best = el; // 문서 순서상 뒤 = 더 안쪽
    }
    return best;
  }

  function clickLike(el) {
    if (!el) return false;
    var target = el.closest('label, a, button, li, [onclick], [role=button], [role=radio]') || el;
    var radio = target.querySelector && target.querySelector('input[type=radio], input[type=checkbox]');
    if (radio && !radio.checked) { radio.click(); }
    target.click();
    return true;
  }

  /* 1) 언어 선택 화면 */
  function languageStep() {
    if (langDone) return false;
    var body = text(document.body);
    var isLangPage = body.indexOf('Tiếng Việt') >= 0 && body.indexOf('한국어') >= 0;
    if (!isLangPage || textInputs().length > 0) return false;

    var ko = findLeaf(function (t) { return t === '한국어' || t.indexOf('한국어') === 0; });
    if (!ko) return false;
    clickLike(ko);
    langDone = true;
    report('한국어 선택 → 확인 누르는 중…');
    setTimeout(function () {
      var ok = findLeaf(function (t) { return t === '확인' || t === 'OK'; });
      if (ok) clickLike(ok);
    }, 400);
    return true;
  }

  /* 2) 입력 칸 채우기 */
  function strongLabel(el) {
    var s = '';
    if (el.id) {
      var l = document.querySelector('label[for="' + el.id.replace(/"/g, '') + '"]');
      if (l) s += ' ' + text(l);
    }
    var p = el.closest('label'); if (p) s += ' ' + text(p);
    s += ' ' + (el.getAttribute('placeholder') || '') + ' ' + (el.getAttribute('name') || '') +
         ' ' + (el.id || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + (el.getAttribute('title') || '');
    return s.toLowerCase();
  }
  function nearLabel(el) {
    // 바로 앞 형제 / 같은 줄(tr, li, 작은 div)의 글자
    var s = '';
    var prev = el.previousElementSibling; if (prev) s += ' ' + text(prev);
    var row = el.closest('tr, li, dl, .form-group, .row, .item, div');
    if (row) s += ' ' + text(row).slice(0, 40);
    return s.toLowerCase();
  }
  function ruleFor(label) {
    for (var i = 0; i < FIELD_RULES.length; i++) {
      var r = FIELD_RULES[i];
      for (var j = 0; j < r.words.length; j++) if (label.indexOf(r.words[j].toLowerCase()) >= 0) return r;
    }
    return null;
  }

  function formatFor(el, key, v) {
    var t = (el.getAttribute('type') || '').toLowerCase();
    var digits = String(v).replace(/\D/g, '');
    if (key === 'birth' && digits.length === 8) {
      if (t === 'date') return digits.slice(0, 4) + '-' + digits.slice(4, 6) + '-' + digits.slice(6, 8);
      var max = parseInt(el.getAttribute('maxlength') || '0', 10);
      if (max === 6) return digits.slice(2); // YYMMDD 형식
    }
    if (key === 'phone' && digits.length >= 10) {
      var ph = el.getAttribute('placeholder') || '';
      if (ph.indexOf('-') >= 0) return digits.replace(/^(\d{3})(\d{3,4})(\d{4})$/, '$1-$2-$3');
      return digits;
    }
    return v;
  }

  function setValue(el, v) {
    if (el.tagName === 'SELECT') {
      var found = -1;
      for (var i = 0; i < el.options.length; i++) {
        var o = el.options[i];
        if (o.value === v || (o.text && o.text.indexOf(v) >= 0)) { found = i; break; }
      }
      if (found < 0) return false;
      el.selectedIndex = found;
    } else {
      var proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      var desc = Object.getOwnPropertyDescriptor(proto, 'value');
      if (desc && desc.set) desc.set.call(el, v); else el.value = v;
    }
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
    el.dispatchEvent(new Event('blur', { bubbles: true }));
    return true;
  }

  function fillStep() {
    var inputs = textInputs();
    if (!inputs.length) return 0;
    var count = 0;
    var usedKeys = {};
    // 1차: 확실한 라벨(label/placeholder/name), 2차: 주변 글자
    [strongLabel, nearLabel].forEach(function (getLabel) {
      inputs.forEach(function (el) {
        if (el.__tyDone) return;
        if (el.value && String(el.value).trim() !== '' && el.tagName !== 'SELECT') { el.__tyDone = true; return; }
        var r = ruleFor(getLabel(el));
        if (!r || usedKeys[r.key]) return;
        var v = P[r.key];
        if (!v) return;
        if (setValue(el, formatFor(el, r.key, v))) {
          el.__tyDone = true; usedKeys[r.key] = true; filledKeys[r.key] = true; count++;
        }
      });
    });
    return count;
  }

  function expiredCheck() {
    var body = text(document.body);
    for (var i = 0; i < EXPIRED_WORDS.length; i++) {
      if (body.indexOf(EXPIRED_WORDS[i]) >= 0) { try { app() && app().expired(); } catch (e) {} return true; }
    }
    return false;
  }

  function run() {
    if (!document.body) return;
    if (expiredCheck()) return;
    if (languageStep()) return;
    fillStep();
    var n = Object.keys(filledKeys).length;
    if (n > 0) report('✔ 내 정보 ' + n + '개 자동 입력 완료 — 나머지 확인 후 직접 제출하세요', true);
  }

  window.__tyAutofill = { run: run };

  // 화면이 바뀌는 페이지(SPA) 대비: 변화가 생기면 다시 시도
  var timer = null;
  new MutationObserver(function () {
    clearTimeout(timer); timer = setTimeout(run, 250);
  }).observe(document.documentElement, { childList: true, subtree: true });

  run();
  setTimeout(run, 800);
  setTimeout(run, 2000);
})(__PROFILE__);
