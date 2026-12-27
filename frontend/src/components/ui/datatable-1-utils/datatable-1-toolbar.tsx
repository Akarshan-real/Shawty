"use client";

import { Search } from "lucide-react";

interface Datatable1ToolbarProps {
  search: string;
  onSearchChange: (value: string) => void;
  totalCount: number;
}

export function Datatable1Toolbar({
  search,
  onSearchChange,
  totalCount,
}: Datatable1ToolbarProps) {
  return (
    <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between py-2">
      <div>
        <h2 className="text-xl font-semibold tracking-tight text-white">
          My Short Links ({totalCount})
        </h2>
        <p className="text-sm text-white/60">
          Copy, open, or delete your shortened links.
        </p>
      </div>

      <div className="relative w-full sm:w-72">
        <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-white/50" />
        <input
          type="search"
          value={search}
          onChange={(e) => onSearchChange(e.target.value)}
          placeholder="Search short code or URL..."
          aria-label="Search short code or URL"
          className="h-9 w-full rounded-full border border-white/15 bg-black/50 pl-9 pr-4 text-sm text-white placeholder:text-white/40 outline-none focus:border-white/50"
        />
      </div>
    </div>
  );
}
