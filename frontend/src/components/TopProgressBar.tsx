"use client";

import { Suspense, useEffect, useRef, useState } from "react";
import { usePathname, useSearchParams } from "next/navigation";
import { AnimatePresence, motion } from "motion/react";

const PROGRESS_START_EVENT = "shawty:progress-start";

export function startTopProgress() {
  if (typeof window !== "undefined") {
    window.dispatchEvent(new Event(PROGRESS_START_EVENT));
  }
}

function TopProgressBarInner() {
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const [visible, setVisible] = useState(false);
  const [progress, setProgress] = useState(0);

  const trickleTimerRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const hideTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const safetyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const activeRef = useRef(false);
  const mountedRef = useRef(false);

  const clearTimers = () => {
    if (trickleTimerRef.current) {
      clearInterval(trickleTimerRef.current);
      trickleTimerRef.current = null;
    }
    if (hideTimerRef.current) {
      clearTimeout(hideTimerRef.current);
      hideTimerRef.current = null;
    }
    if (safetyTimerRef.current) {
      clearTimeout(safetyTimerRef.current);
      safetyTimerRef.current = null;
    }
  };

  const finishProgress = () => {
    clearTimers();
    if (!activeRef.current) {
      return;
    }
    activeRef.current = false;
    setProgress(100);
    hideTimerRef.current = setTimeout(() => {
      setVisible(false);
      setProgress(0);
    }, 280);
  };

  const startProgress = () => {
    clearTimers();
    activeRef.current = true;
    setVisible(true);
    setProgress(18);

    trickleTimerRef.current = setInterval(() => {
      setProgress((prev) => {
        if (prev >= 88) {
          return prev;
        }
        const step = prev < 50 ? 12 : prev < 75 ? 6 : 2;
        return Math.min(88, prev + step);
      });
    }, 180);

    safetyTimerRef.current = setTimeout(finishProgress, 8000);
  };

  useEffect(() => {
    if (!mountedRef.current) {
      mountedRef.current = true;
      return;
    }
    if (activeRef.current) {
      finishProgress();
      return;
    }
    // Programmatic router.push/replace or browser Back/Forward
    clearTimers();
    setVisible(true);
    setProgress(40);
    hideTimerRef.current = setTimeout(() => {
      setProgress(100);
      hideTimerRef.current = setTimeout(() => {
        setVisible(false);
        setProgress(0);
      }, 240);
    }, 80);
  }, [pathname, searchParams]);

  useEffect(() => {
    const handleStart = () => startProgress();
    window.addEventListener(PROGRESS_START_EVENT, handleStart);

    const handleClick = (event: MouseEvent) => {
      if (
        event.defaultPrevented ||
        event.button !== 0 ||
        event.metaKey ||
        event.ctrlKey ||
        event.shiftKey ||
        event.altKey
      ) {
        return;
      }

      const target = event.target as HTMLElement | null;
      const anchor = target?.closest("a[href]") as HTMLAnchorElement | null;
      if (!anchor) {
        return;
      }
      if (anchor.target && anchor.target !== "_self") {
        return;
      }
      if (anchor.hasAttribute("download")) {
        return;
      }

      try {
        const nextUrl = new URL(anchor.href, window.location.href);
        if (nextUrl.origin !== window.location.origin) {
          return;
        }
        if (
          nextUrl.pathname === window.location.pathname &&
          nextUrl.search === window.location.search
        ) {
          return;
        }
        startProgress();
      } catch {
        // Ignore malformed URLs.
      }
    };

    document.addEventListener("click", handleClick, true);
    return () => {
      window.removeEventListener(PROGRESS_START_EVENT, handleStart);
      document.removeEventListener("click", handleClick, true);
      clearTimers();
    };
  }, []);

  return (
    <AnimatePresence>
      {visible && (
        <motion.div
          aria-hidden="true"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="pointer-events-none fixed top-0 left-0 right-0 z-[100] h-[2px] bg-transparent"
        >
          <motion.div
            className="h-full bg-white shadow-[0_0_10px_rgba(255,255,255,0.85)]"
            initial={{ width: "0%" }}
            animate={{ width: `${progress}%` }}
            transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
          />
        </motion.div>
      )}
    </AnimatePresence>
  );
}

export default function TopProgressBar() {
  return (
    <Suspense fallback={null}>
      <TopProgressBarInner />
    </Suspense>
  );
}
