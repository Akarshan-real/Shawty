"use client";

import { useEffect, useState } from "react";
import { motion, type Variants } from "motion/react";
import { cn } from "@/lib/utils";
import { Card, CardContent } from "@/components/ui/card";
import { LiquidButton } from "@/components/ui/liquid-button";
import { Swirling } from "@/components/swirling";
import {
  DEFAULT_PFP,
  PFP_OPTIONS,
  formatPfpLabel,
  getPfpSrc,
  type PFP,
} from "@/types/Pfp";

interface AvatarPickerProps {
  value?: PFP;
  username?: string;
  saving?: boolean;
  onSave?: (pfp: PFP) => void | Promise<void>;
}

const mainAvatarVariants: Variants = {
  initial: {
    y: 12,
    opacity: 0,
  },
  animate: {
    y: 0,
    opacity: 1,
    transition: {
      type: "spring",
      stiffness: 220,
      damping: 20,
    },
  },
};

const pickerVariants: { container: Variants; item: Variants } = {
  container: {
    initial: { opacity: 0 },
    animate: {
      opacity: 1,
      transition: {
        staggerChildren: 0.02,
      },
    },
  },
  item: {
    initial: {
      y: 10,
      opacity: 0,
    },
    animate: {
      y: 0,
      opacity: 1,
      transition: {
        type: "spring",
        stiffness: 300,
        damping: 24,
      },
    },
  },
};

export function AvatarPicker({
  value = DEFAULT_PFP,
  username,
  saving = false,
  onSave,
}: AvatarPickerProps) {
  const [selectedPfp, setSelectedPfp] = useState<PFP>(value);
  const [rotationCount, setRotationCount] = useState(0);

  useEffect(() => {
    setSelectedPfp(value);
  }, [value]);

  const handleAvatarSelect = (pfp: PFP) => {
    if (saving) {
      return;
    }
    setRotationCount((prev) => prev + 360);
    setSelectedPfp(pfp);
  };

  const hasChanges = selectedPfp !== value;

  return (
    <motion.div initial="initial" animate="animate" className="w-full">
      <Card className="w-full overflow-hidden rounded-3xl border border-white/15 bg-[#0a0a0a]/90 text-white ring-0">
        <CardContent className="p-6">
          <div className="flex flex-col items-center gap-6 sm:flex-row sm:items-center sm:gap-8">
            <div className="flex w-48 shrink-0 flex-col items-center text-center">
              <motion.div
                className="relative h-24 w-24 rounded-full overflow-hidden border-2 border-white/30 bg-black/60 flex items-center justify-center"
                variants={mainAvatarVariants}
              >
                <motion.img
                  src={getPfpSrc(selectedPfp)}
                  alt={formatPfpLabel(selectedPfp)}
                  width={96}
                  height={96}
                  className="h-full w-full object-cover"
                  animate={{ rotate: rotationCount }}
                  transition={{
                    duration: 0.65,
                    ease: [0.4, 0, 0.2, 1],
                  }}
                />
              </motion.div>

              <p className="mt-3 w-full truncate text-sm font-medium text-white">
                {username ? username : "Me"} — {formatPfpLabel(selectedPfp)}
              </p>
              <p className="text-xs text-white/60 mb-3">
                {hasChanges ? "Unsaved selection" : "Current avatar"}
              </p>

              <LiquidButton
                type="button"
                variant="dark"
                disabled={saving || !hasChanges}
                onClick={() => onSave?.(selectedPfp)}
                className="whitespace-nowrap px-5 py-2 text-xs disabled:opacity-50"
              >
                {saving ? (
                  <>
                    <Swirling className="size-3.5 shrink-0" />
                    Saving...
                  </>
                ) : (
                  "Save Avatar"
                )}
              </LiquidButton>
            </div>

            <motion.div
              className="grid flex-1 grid-cols-5 sm:grid-cols-7 gap-2.5 justify-items-center"
              variants={pickerVariants.container}
            >
              {PFP_OPTIONS.map((pfp) => {
                const isSelected = selectedPfp === pfp;
                return (
                  <motion.button
                    key={pfp}
                    type="button"
                    disabled={saving}
                    onClick={() => handleAvatarSelect(pfp)}
                    title={formatPfpLabel(pfp)}
                    className={cn(
                      "relative h-12 w-12 rounded-full overflow-hidden border transition-all duration-200 cursor-pointer disabled:opacity-60",
                      isSelected
                        ? "border-white ring-2 ring-white ring-offset-2 ring-offset-[#0a0a0a] scale-105"
                        : "border-white/20 hover:border-white/60",
                    )}
                    variants={pickerVariants.item}
                    whileHover={saving ? undefined : { y: -2 }}
                    whileTap={saving ? undefined : { scale: 0.95 }}
                    aria-label={`Select ${formatPfpLabel(pfp)} avatar`}
                    aria-pressed={isSelected}
                  >
                    <img
                      src={getPfpSrc(pfp)}
                      alt={formatPfpLabel(pfp)}
                      width={48}
                      height={48}
                      className="h-full w-full object-cover"
                    />
                  </motion.button>
                );
              })}
            </motion.div>
          </div>
        </CardContent>
      </Card>
    </motion.div>
  );
}
