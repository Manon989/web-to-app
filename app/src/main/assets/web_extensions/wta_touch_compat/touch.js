(() => {
  'use strict';
  const marker = 'data-wta-touch-control';
  const editable = 'textarea, select, input:not([type="button"]):not([type="submit"]):not([type="reset"]):not([type="checkbox"]):not([type="radio"]), [contenteditable]:not([contenteditable="false"])';
  const nativeControls = "button, a[href], summary, label, input[type=\"button\"], input[type=\"submit\"], input[type=\"reset\"], input[type=\"checkbox\"], input[type=\"radio\"], [role=\"button\"], [role=\"link\"], [role=\"tab\"], [role=\"menuitem\"], [role=\"switch\"], [role=\"checkbox\"], [onclick]";
  const candidate = 'div, span, i, img, svg, li, td, p, strong, small, [tabindex]';
  const pending = new Set();
  let scheduled = false;
  function classify(el) {
    if (!(el instanceof Element) || !el.isConnected || el.closest(editable) || el.isContentEditable) return;
    if (el.closest(nativeControls)) return;
    if (!el.matches(candidate)) return;
    // Avoid treating large selectable message containers or layout roots as controls.
    if (el === document.body || el === document.documentElement || el.matches('.mes, .mes_text, #chat')) return;
    const cursor = getComputedStyle(el).cursor;
    const parent = el.parentElement;
    const parentPointer = parent && getComputedStyle(parent).cursor === 'pointer';
    if (cursor === 'pointer' && !parentPointer) {
      el.setAttribute(marker, '');
    } else if (el.hasAttribute(marker)) {
      el.removeAttribute(marker);
    }
  }
  function enqueue(root) {
    if (!(root instanceof Element)) return;
    pending.add(root);
    if (!scheduled) {
      scheduled = true;
      requestAnimationFrame(flush);
    }
  }
  function flush() {
    scheduled = false;
    const roots = Array.from(pending);
    pending.clear();
    for (const root of roots) {
      if (!root.isConnected) continue;
      classify(root);
      for (const el of root.querySelectorAll(candidate)) classify(el);
    }
  }
  const observer = new MutationObserver(records => {
    for (const record of records) {
      if (record.type === 'attributes') enqueue(record.target);
      else for (const node of record.addedNodes) enqueue(node);
    }
  });
  observer.observe(document, {subtree:true, childList:true, attributes:true, attributeFilter:['class','style','role','onclick','contenteditable']});
  if (document.documentElement) enqueue(document.documentElement);
  document.addEventListener('DOMContentLoaded', () => enqueue(document.documentElement), {once:true});
  // Diagnostics are local to the browser console: no page text, coordinates,
  // URLs, network requests, or native bridge permissions.
  let gesture = null;
  let logs = 0;
  function diagnostic(kind, info) {
    if (logs++ < 24) console.debug('[WTA touch]', kind, info);
  }
  diagnostic('ready', {frame: window !== window.top});
  function isControl(target) {
    return target instanceof Element && !target.closest(editable) &&
      !!target.closest(nativeControls + ', [' + marker + ']');
  }
  document.addEventListener('pointerdown', e => {
    if (e.pointerType !== 'touch') return;
    gesture = {id:e.pointerId, start:performance.now(), control:isControl(e.target), moved:false, x:e.clientX, y:e.clientY};
  }, {capture:true, passive:true});
  document.addEventListener('pointermove', e => {
    if (gesture && gesture.id === e.pointerId && Math.hypot(e.clientX-gesture.x,e.clientY-gesture.y)>12) gesture.moved=true;
  }, {capture:true, passive:true});
  document.addEventListener('pointercancel', e => {
    if (gesture && gesture.id === e.pointerId) {
      if (gesture.control) diagnostic('cancel', {moved:gesture.moved});
      gesture=null;
    }
  }, {capture:true, passive:true});
  document.addEventListener('pointerup', e => {
    if (!gesture || gesture.id !== e.pointerId) return;
    const g=gesture;
    if (g.control && !g.moved) {
      setTimeout(() => {
        if (gesture === g) {diagnostic('tap without click', {duration:Math.round(performance.now()-g.start)}); gesture=null;}
      }, 450);
    } else gesture=null;
  }, {capture:true, passive:true});
  document.addEventListener('click', () => {
    if (gesture && gesture.control) diagnostic('click', {duration:Math.round(performance.now()-gesture.start)});
    gesture=null;
  }, {capture:true, passive:true});
  document.addEventListener('selectionchange', () => {
    if (gesture && gesture.control && !gesture.moved && !window.getSelection()?.isCollapsed) diagnostic('selection on control', {});
  }, {passive:true});
})();
