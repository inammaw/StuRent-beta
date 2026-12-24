// Put the hint in the same modal layer as its trigger, above scrollable cards.
export function hint(button: HTMLElement) {
  let bubble: HTMLSpanElement | undefined;
  function hide() {
    bubble?.remove();
    bubble = undefined;
    window.removeEventListener("scroll", hide, true);
    window.removeEventListener("resize", hide);
    document.removeEventListener("keydown", dismiss, true);
  }
  function dismiss(e: KeyboardEvent) {
    if (e.key === "Escape") {
      e.preventDefault();
      hide();
    }
  }
  function show(event: Event) {
    if (bubble || (event.type === "focus" && !button.matches(":focus-visible")))
      return;
    const label = button.dataset.hint || button.getAttribute("aria-label");
    if (!label) return;
    bubble = document.createElement("span");
    bubble.className = "action-tip";
    bubble.textContent = label;
    bubble.setAttribute("aria-hidden", "true");
    bubble.popover = "manual";
    (button.closest("dialog") || document.body).append(bubble);
    bubble.showPopover?.();
    const box = button.getBoundingClientRect();
    const x = box.left + (box.width - bubble.offsetWidth) / 2;
    const y = box.top - bubble.offsetHeight - 8;
    bubble.style.left =
      Math.max(8, Math.min(x, innerWidth - bubble.offsetWidth - 8)) + "px";
    bubble.style.top = (y < 8 ? box.bottom + 8 : y) + "px";
    window.addEventListener("scroll", hide, true);
    window.addEventListener("resize", hide);
    document.addEventListener("keydown", dismiss, true);
  }
  function hover(e: PointerEvent) {
    if (e.pointerType !== "touch") show(e);
  }
  button.addEventListener("pointerenter", hover);
  button.addEventListener("focus", show);
  button.addEventListener("pointerleave", hide);
  button.addEventListener("blur", hide);
  button.addEventListener("click", hide);
  return () => {
    hide();
    button.removeEventListener("pointerenter", hover);
    button.removeEventListener("focus", show);
    button.removeEventListener("pointerleave", hide);
    button.removeEventListener("blur", hide);
    button.removeEventListener("click", hide);
  };
}
