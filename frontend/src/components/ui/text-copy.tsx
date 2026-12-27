"use client";

import { useState, useEffect } from "react";
import { cn } from "@/lib/utils";

export interface CopyCodeProps {
  value: string;
  copiedLabel?: string;
  className?: string;
}

export function CopyCode({
  value,
  copiedLabel = "Link Copied!",
  className,
}: CopyCodeProps) {
  const [copied, setCopied] = useState(false);
  const [showConfirmation, setShowConfirmation] = useState(false);
  const [progress, setProgress] = useState(0);
  const duration = 2200;

  useEffect(() => {
    if (copied) {
      // Delay showing confirmation to allow blur-out animation
      const showTimer = setTimeout(() => {
        setShowConfirmation(true);
      }, 220);

      setProgress(0);
      const startTime = Date.now();

      const interval = setInterval(() => {
        const elapsed = Date.now() - startTime;
        const newProgress = Math.min((elapsed / duration) * 100, 100);
        setProgress(newProgress);

        if (elapsed >= duration) {
          clearInterval(interval);
          setShowConfirmation(false);
          setTimeout(() => {
            setCopied(false);
            setProgress(0);
          }, 250);
        }
      }, 16);

      return () => {
        clearInterval(interval);
        clearTimeout(showTimer);
      };
    }
  }, [copied]);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(value);
    } catch {
      // Fallback for when Clipboard API is blocked
      const textArea = document.createElement("textarea");
      textArea.value = value;
      textArea.style.position = "fixed";
      textArea.style.left = "-9999px";
      textArea.style.top = "-9999px";
      document.body.appendChild(textArea);
      textArea.focus();
      textArea.select();
      document.execCommand("copy");
      document.body.removeChild(textArea);
    }
    setCopied(true);
  };

  return (
    <div
      className={cn(
        "relative overflow-hidden flex items-center justify-center bg-[#1f1f1e] rounded-full px-10 py-3 min-w-80 h-16",
        className
      )}
    >
      {/* Progress background */}
      <div
        className="absolute left-0 top-0 bottom-0 bg-[#2a2a29]"
        style={{
          width: `${progress}%`,
          opacity: copied ? 1 : 0,
          transition: "opacity 0.3s cubic-bezier(0.4, 0, 0.2, 1)",
        }}
      />

      {/* Original content - url and copy button */}
      <div
        className="absolute inset-0 flex items-center justify-between gap-3 pl-8 pr-2"
        style={{
          opacity: copied ? 0 : 1,
          filter: copied ? "blur(12px)" : "blur(0px)",
          transform: copied ? "scale(0.92)" : "scale(1)",
          transition: "all 0.3s cubic-bezier(0.4, 0, 0.2, 1)",
          pointerEvents: copied ? "none" : "auto",
          zIndex: copied ? 0 : 20,
        }}
      >
        <span
          title={value}
          className="text-lg font-medium tracking-wide text-white/80 select-all truncate flex-1"
        >
          {value}
        </span>
        <button
          type="button"
          onClick={handleCopy}
          className="bg-[#2a2a29] hover:bg-[#353534] text-[#e5e5e4] font-medium text-base px-6 py-2.5 rounded-full shadow-sm shadow-black/30 transition-all duration-300 hover:shadow-md hover:shadow-black/50 active:scale-95 cursor-pointer select-none"
        >
          Copy
        </button>
      </div>

      {/* Confirmation content */}
      <div
        className="relative flex items-center gap-3"
        style={{
          opacity: showConfirmation ? 1 : 0,
          filter: showConfirmation ? "blur(0px)" : "blur(12px)",
          transform: showConfirmation ? "scale(1)" : "scale(1.08)",
          transition: "all 0.45s cubic-bezier(0.4, 0, 0.2, 1)",
          pointerEvents: "none",
          zIndex: 10,
        }}
      >
        <div className="w-7 h-7 bg-[#e5e5e4] rounded-full flex items-center justify-center">
          <svg
            className="w-4 h-4 text-[#141413]"
            fill="none"
            stroke="currentColor"
            viewBox="0 0 24 24"
          >
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={3}
              d="M5 13l4 4L19 7"
              style={{
                strokeDasharray: 24,
                strokeDashoffset: showConfirmation ? 0 : 24,
                transition: "stroke-dashoffset 0.35s cubic-bezier(0.4, 0, 0.2, 1) 0.15s",
              }}
            />
          </svg>
        </div>
        <span className="text-xl font-semibold text-[#e5e5e4]">
          {copiedLabel}
        </span>
      </div>
    </div>
  );
}
