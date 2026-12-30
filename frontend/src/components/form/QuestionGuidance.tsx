import { useEffect, useId, useRef, useState } from "react";
import { questionnaireGuidance } from "../../constants/questionnaireGuidance";
import type { QuestionnaireGuidance as Guidance, QuestionnaireGuidanceKey } from "../../constants/questionnaireGuidance";

export default function QuestionGuidance({ guidanceKey }: { guidanceKey: QuestionnaireGuidanceKey }) {
  const guidance: Guidance = questionnaireGuidance[guidanceKey];
  const id = useId();
  const trigger = useRef<HTMLButtonElement>(null);
  const panel = useRef<HTMLDivElement>(null);
  const pinned = useRef(false);
  const [open, setOpen] = useState(false);

  function show() {
    const button = trigger.current;
    const content = panel.current;
    if (button && content && !content.matches(":popover-open")) {
      positionPanel(button, content);
      content.showPopover();
    }
  }

  useEffect(() => {
    const button = trigger.current;
    const content = panel.current;
    if (!open || !button || !content) return;

    const reposition = (event: Event) => {
      if (event.target !== content) positionPanel(button, content);
    };

    window.addEventListener("resize", reposition);
    window.addEventListener("scroll", reposition, true);
    return () => {
      window.removeEventListener("resize", reposition);
      window.removeEventListener("scroll", reposition, true);
    };
  }, [open]);

  return (
    <div
      className="question-guidance"
      onPointerEnter={(event) => { if (event.pointerType === "mouse") show(); }}
      onPointerLeave={(event) => {
        if (event.pointerType === "mouse" && !pinned.current &&
            !event.currentTarget.contains(document.activeElement)) panel.current?.hidePopover();
      }}
      onBlur={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget) && !event.currentTarget.matches(":hover")) {
          panel.current?.hidePopover();
        }
      }}
    >
      <button
        ref={trigger}
        type="button"
        className="question-guidance-trigger"
        aria-label={`About ${guidance.title}`}
        aria-expanded={open}
        aria-controls={id}
        onFocus={(event) => { if (event.currentTarget.matches(":focus-visible")) show(); }}
        onClick={() => {
          if (pinned.current && panel.current?.matches(":popover-open")) {
            panel.current.hidePopover();
          } else {
            pinned.current = true;
            show();
          }
        }}
      >
        <svg viewBox="0 0 20 20" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.5" aria-hidden="true">
          <circle cx="10" cy="10" r="8" />
          <path d="M10 9v5" strokeLinecap="round" />
          <circle cx="10" cy="6" r=".9" fill="currentColor" stroke="none" />
        </svg>
      </button>
      <div
        ref={panel}
        id={id}
        className="question-guidance-panel"
        popover="auto"
        role="region"
        aria-labelledby={`${id}-title`}
        tabIndex={0}
        onToggle={(event) => {
          const visible = event.currentTarget.matches(":popover-open");
          if (!visible) pinned.current = false;
          setOpen(visible);
        }}
        onKeyDown={(event) => {
          if (event.key === "Escape") {
            event.preventDefault();
            trigger.current?.focus();
            panel.current?.hidePopover();
          }
        }}
      >
        <h3 id={`${id}-title`}>{guidance.title}</h3>
        {guidance.introduction && <p>{guidance.introduction}</p>}
        <ul>
          {guidance.examples.map((example) => <li key={example}>{example}</li>)}
        </ul>
        {guidance.conclusion && <p>{guidance.conclusion}</p>}
      </div>
    </div>
  );
}

function positionPanel(button: HTMLButtonElement, panel: HTMLDivElement) {
  const { left, top, bottom } = button.getBoundingClientRect();
  const inset = 8;
  const viewportWidth = document.documentElement.clientWidth;
  const viewportHeight = window.innerHeight;
  const width = Math.min(352, viewportWidth - 2 * inset);
  const below = viewportHeight - bottom - inset;
  const above = top - inset;
  const placeAbove = below < 280 && above > below;

  if (bottom <= 0 || top >= viewportHeight) {
    panel.hidePopover();
    return;
  }
  panel.style.width = `${width}px`;
  panel.style.left = `${Math.max(inset, Math.min(left, viewportWidth - width - inset))}px`;
  panel.style.top = placeAbove ? "auto" : `${bottom}px`;
  panel.style.bottom = placeAbove ? `${viewportHeight - top}px` : "auto";
  panel.style.maxHeight = `${Math.min(352, placeAbove ? above : below)}px`;
}
