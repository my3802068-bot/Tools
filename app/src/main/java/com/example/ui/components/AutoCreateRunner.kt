package com.example.ui.components

import org.json.JSONObject
import kotlin.random.Random

/**
 * Generates JavaScript payloads for step-by-step Facebook mobile registration
 * filling using the user's queued phone number & configured password, followed by
 * automatic SMS "Resend code" clicks (never Call or WhatsApp).
 */
object AutoCreateScripts {
    data class ProfileData(
        val firstName: String,
        val lastName: String,
        val phoneWithPlus: String,
        val password: String,
        val birthDay: Int,
        val birthMonth: Int,
        val birthYear: Int,
        val isMale: Boolean
    )

    private val FIRST_NAMES = listOf(
        "Arafat", "Nadia", "Tariq", "Sadia", "Imran", "Farhana", "Rakib", "Mim",
        "Hasan", "Nusrat", "Jubayer", "Tasnim", "Shafin", "Raisa", "Siam", "Anika",
        "Daniel", "Sofia", "David", "Maria", "Lucas", "Emma", "Kevin", "Hannah"
    )

    private val LAST_NAMES = listOf(
        "Rahman", "Islam", "Hossain", "Ahmed", "Karim", "Akter", "Khan", "Chowdhury",
        "Siddique", "Mahmud", "Alam", "Jahan", "Miller", "Carter", "Brooks", "Reed",
        "Bennett", "Hayes", "Foster", "Rivera"
    )

    fun generateProfile(numberDigits: String, userPassword: String): ProfileData {
        val clean = numberDigits.filter { it.isDigit() }
        val phoneWithPlus = if (clean.startsWith("+")) clean else "+$clean"
        return ProfileData(
            firstName = FIRST_NAMES.random(),
            lastName = LAST_NAMES.random(),
            phoneWithPlus = phoneWithPlus,
            password = userPassword,
            birthDay = Random.nextInt(1, 28),
            birthMonth = Random.nextInt(1, 13),
            birthYear = Random.nextInt(1995, 2004),
            isMale = Random.nextBoolean()
        )
    }

    /**
     * Inspects the current registration page, fills visible inputs (name, birthday, gender,
     * phone number, password), and clicks the primary Next/Sign Up/Continue action.
     *
     * Returns one of:
     * - OTP_SCREEN: confirmation code page reached
     * - CHECKPOINT: captcha / suspended / checkpoint detected
     * - FILLED:<detail>: filled field(s) and/or clicked next
     * - WAIT: page still loading or no actionable control right now
     */
    fun buildStepFillAndAdvanceScript(profile: ProfileData): String {
        val pJson = JSONObject().apply {
            put("first", profile.firstName)
            put("last", profile.lastName)
            put("full", "${profile.firstName} ${profile.lastName}")
            put("phone", profile.phoneWithPlus)
            put("pass", profile.password)
            put("day", profile.birthDay.toString())
            put("month", profile.birthMonth.toString())
            put("year", profile.birthYear.toString())
            put("gender", if (profile.isMale) "2" else "1")
        }.toString()

        return """
        (function(){
          var P = $pJson;
          var url = (location.href || '').toLowerCase();
          var bodyText = ((document.body && document.body.innerText) || '').toLowerCase();

          function isVisible(el){
            if (!el) return false;
            var r = el.getBoundingClientRect();
            return r.width > 0 && r.height > 0 && window.getComputedStyle(el).visibility !== 'hidden';
          }

          function setNativeValue(el, val){
            if (!el) return false;
            try {
              el.focus();
              var proto = el.tagName === 'SELECT' ? HTMLSelectElement.prototype : HTMLInputElement.prototype;
              var desc = Object.getOwnPropertyDescriptor(proto, 'value');
              if (desc && desc.set) desc.set.call(el, val);
              else el.value = val;
              el.dispatchEvent(new Event('input', {bubbles:true}));
              el.dispatchEvent(new Event('change', {bubbles:true}));
              el.dispatchEvent(new Event('blur', {bubbles:true}));
              return true;
            } catch(e){ return false; }
          }

          function clickBtnMatching(patterns){
            var nodes = Array.from(document.querySelectorAll('button, input[type="submit"], a, [role="button"]'));
            for (var i = 0; i < nodes.length; i++){
              var el = nodes[i];
              if (!isVisible(el) || el.disabled) continue;
              var t = ((el.innerText || el.value || el.getAttribute('aria-label') || '') + '').trim().toLowerCase();
              for (var j = 0; j < patterns.length; j++){
                if (t === patterns[j] || (patterns[j].length > 3 && t.indexOf(patterns[j]) !== -1)){
                  el.click();
                  return t;
                }
              }
            }
            return '';
          }

          // Detect OTP confirmation screen first
          if (
            url.indexOf('confirm') !== -1 ||
            url.indexOf('/conf/') !== -1 ||
            bodyText.indexOf('enter the confirmation code') !== -1 ||
            bodyText.indexOf('enter the 5-digit code') !== -1 ||
            bodyText.indexOf('enter the 6-digit code') !== -1 ||
            bodyText.indexOf('enter confirmation code') !== -1 ||
            bodyText.indexOf('we sent a code') !== -1 ||
            bodyText.indexOf("i didn't get the code") !== -1 ||
            bodyText.indexOf("didn't receive a code") !== -1
          ) {
            return 'OTP_SCREEN';
          }

          // Detect CAPTCHA / checkpoint
          if (
            bodyText.indexOf('enter the characters you see') !== -1 ||
            bodyText.indexOf('security check') !== -1 ||
            bodyText.indexOf('confirm you\'re human') !== -1 ||
            bodyText.indexOf('choose a security check') !== -1
          ) {
            return 'CHECKPOINT';
          }

          // If on landing/login page, tap "Create new account"
          var createClicked = clickBtnMatching([
            'create new account',
            'create account',
            'get started',
            'join facebook'
          ]);
          if (createClicked) return 'FILLED:start:' + createClicked;

          var actions = [];
          var inputs = Array.from(document.querySelectorAll('input, select')).filter(isVisible);

          // First & Last name
          var fnInput = inputs.find(function(e){
            var m = (e.name + ' ' + e.placeholder + ' ' + (e.getAttribute('aria-label')||'')).toLowerCase();
            return e.tagName === 'INPUT' && (m.indexOf('first') !== -1 || m.indexOf('firstname') !== -1);
          });
          var lnInput = inputs.find(function(e){
            var m = (e.name + ' ' + e.placeholder + ' ' + (e.getAttribute('aria-label')||'')).toLowerCase();
            return e.tagName === 'INPUT' && (m.indexOf('last') !== -1 || m.indexOf('surname') !== -1 || m.indexOf('lastname') !== -1);
          });
          if (fnInput && !fnInput.value) { setNativeValue(fnInput, P.first); actions.push('first'); }
          if (lnInput && !lnInput.value) { setNativeValue(lnInput, P.last); actions.push('last'); }

          // Birthday selects or date input
          var daySel = document.querySelector('select[name*="day" i], select[id*="day" i]');
          var monSel = document.querySelector('select[name*="month" i], select[id*="month" i]');
          var yrSel  = document.querySelector('select[name*="year" i], select[id*="year" i]');
          if (daySel && isVisible(daySel) && daySel.value !== P.day) { setNativeValue(daySel, P.day); actions.push('day'); }
          if (monSel && isVisible(monSel) && monSel.value !== P.month) { setNativeValue(monSel, P.month); actions.push('month'); }
          if (yrSel && isVisible(yrSel) && yrSel.value !== P.year) { setNativeValue(yrSel, P.year); actions.push('year'); }

          var dateInput = inputs.find(function(e){ return e.type === 'date'; });
          if (dateInput && !dateInput.value) {
            var mm = P.month.length < 2 ? '0' + P.month : P.month;
            var dd = P.day.length < 2 ? '0' + P.day : P.day;
            setNativeValue(dateInput, P.year + '-' + mm + '-' + dd);
            actions.push('date');
          }

          // Gender radio or button
          var genderRadios = Array.from(document.querySelectorAll('input[type="radio"][name*="sex" i], input[type="radio"][name*="gender" i]'));
          if (genderRadios.length > 0) {
            var anyChecked = genderRadios.some(function(r){ return r.checked; });
            if (!anyChecked) {
              var target = genderRadios.find(function(r){ return r.value === P.gender; }) || genderRadios[0];
              if (target) { target.click(); actions.push('gender'); }
            }
          }

          // Phone input
          var phoneInput = inputs.find(function(e){
            if (e.tagName !== 'INPUT') return false;
            var m = (e.type + ' ' + e.name + ' ' + e.placeholder + ' ' + (e.getAttribute('aria-label')||'')).toLowerCase();
            return m.indexOf('mobile') !== -1 || m.indexOf('phone') !== -1 || m.indexOf('reg_email') !== -1 || m.indexOf('tel') !== -1 || m.indexOf('contactpoint') !== -1;
          });
          if (phoneInput) {
            var curDigits = (phoneInput.value || '').replace(/\D/g, '');
            var targetDigits = P.phone.replace(/\D/g, '');
            if (curDigits !== targetDigits) {
              setNativeValue(phoneInput, P.phone);
              actions.push('phone');
            }
          }

          // Password input
          var passInput = inputs.find(function(e){
            return e.tagName === 'INPUT' && (e.type === 'password' || (e.name||'').toLowerCase().indexOf('passwd') !== -1);
          });
          if (passInput && !passInput.value) {
            setNativeValue(passInput, P.pass);
            actions.push('pass');
          }

          // Try advancing step
          var clicked = clickBtnMatching([
            'sign up',
            'i agree',
            'agree',
            'next',
            'continue',
            'submit',
            'ok'
          ]);
          if (clicked) actions.push('click:' + clicked);

          return actions.length > 0 ? ('FILLED:' + actions.join(',')) : 'WAIT';
        })();
        """.trimIndent()
    }

    /**
     * Triggers SMS-only resend on the confirmation code page.
     * Never clicks WhatsApp or Phone Call options.
     *
     * Returns:
     * - RESENT:<label> : clicked resend / send SMS again
     * - MENU_OPENED:<label> : opened "I didn't get the code" sheet
     * - WAITING_BTN : resend button not visible or currently cooling down
     */
    fun buildSmsResendScript(): String {
        return """
        (function(){
          function isVisible(el){
            if (!el) return false;
            var r = el.getBoundingClientRect();
            return r.width > 0 && r.height > 0 && window.getComputedStyle(el).visibility !== 'hidden';
          }
          function isForbidden(text){
            return text.indexOf('whatsapp') !== -1 || text.indexOf('call me') !== -1 || text.indexOf('voice call') !== -1;
          }

          var nodes = Array.from(document.querySelectorAll('a, button, [role="button"], input[type="submit"], span, div')).filter(isVisible);

          // 1. Prefer direct SMS resend actions
          var smsDirect = [
            'send sms again',
            'send code again',
            'resend code',
            'resend sms',
            'get a new code',
            'send code via sms',
            'try via sms'
          ];
          for (var i = 0; i < nodes.length; i++){
            var el = nodes[i];
            if (el.disabled || el.getAttribute('aria-disabled') === 'true') continue;
            var t = ((el.innerText || el.value || el.getAttribute('aria-label') || '') + '').trim().toLowerCase();
            if (!t || t.length > 60 || isForbidden(t)) continue;
            for (var j = 0; j < smsDirect.length; j++){
              if (t.indexOf(smsDirect[j]) !== -1){
                el.click();
                return 'RESENT:' + t.slice(0, 32);
              }
            }
          }

          // 2. Otherwise open "I didn't get the code" menu to reveal SMS option
          var menuTriggers = [
            "i didn't get the code",
            "didn't get a code",
            "didn't receive a code",
            "didn't receive the code",
            "resend confirmation code",
            "not received"
          ];
          for (var k = 0; k < nodes.length; k++){
            var m = nodes[k];
            if (m.disabled || m.getAttribute('aria-disabled') === 'true') continue;
            var mt = ((m.innerText || m.value || m.getAttribute('aria-label') || '') + '').trim().toLowerCase();
            if (!mt || mt.length > 60 || isForbidden(mt)) continue;
            for (var q = 0; q < menuTriggers.length; q++){
              if (mt.indexOf(menuTriggers[q]) !== -1){
                m.click();
                return 'MENU_OPENED:' + mt.slice(0, 32);
              }
            }
          }

          return 'WAITING_BTN';
        })();
        """.trimIndent()
    }

    /**
     * Fills an arrived OTP code into the confirmation code input field if visible.
     */
    fun buildFillOtpScript(otpCode: String): String {
        val clean = otpCode.filter { it.isDigit() }
        return """
        (function(){
          var code = '$clean';
          if (!code) return 'EMPTY';
          var inputs = Array.from(document.querySelectorAll('input'));
          var target = inputs.find(function(e){
            var m = (e.type + ' ' + e.name + ' ' + e.placeholder + ' ' + (e.getAttribute('aria-label')||'')).toLowerCase();
            return e.offsetParent !== null && (m.indexOf('code') !== -1 || m.indexOf('otp') !== -1 || e.inputMode === 'numeric' || e.type === 'number');
          });
          if (!target) return 'NO_INPUT';
          var desc = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value');
          if (desc && desc.set) desc.set.call(target, code); else target.value = code;
          target.dispatchEvent(new Event('input', {bubbles:true}));
          target.dispatchEvent(new Event('change', {bubbles:true}));
          return 'OTP_FILLED';
        })();
        """.trimIndent()
    }
}
