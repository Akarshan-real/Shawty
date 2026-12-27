"use client";

import { ChevronLeft, ChevronRight } from "lucide-react";
import { Button } from "@/components/ui/button";

interface Datatable1PaginationProps {
  page: number;
  pageSize: number;
  total: number;
  onPageChange: (page: number) => void;
}

export function Datatable1Pagination({
  page,
  pageSize,
  total,
  onPageChange,
}: Datatable1PaginationProps) {
  const totalPages = Math.max(1, Math.ceil(total / pageSize));
  const start = total === 0 ? 0 : (page - 1) * pageSize + 1;
  const end = Math.min(page * pageSize, total);

  return (
    <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between border-t border-white/10 px-4 py-3 text-sm text-white/60">
      <span>
        Showing <strong className="font-medium text-white">{start}</strong>–
        <strong className="font-medium text-white">{end}</strong> of{" "}
        <strong className="font-medium text-white">{total}</strong>
      </span>

      <div className="flex items-center gap-2">
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={page <= 1}
          onClick={() => onPageChange(page - 1)}
          className="cursor-pointer border-white/15 bg-transparent text-white hover:bg-white/10 hover:text-white disabled:opacity-40"
        >
          <ChevronLeft className="size-4" />
          Previous
        </Button>
        <span className="px-2 text-xs text-white/70">
          Page {page} of {totalPages}
        </span>
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={page >= totalPages}
          onClick={() => onPageChange(page + 1)}
          className="cursor-pointer border-white/15 bg-transparent text-white hover:bg-white/10 hover:text-white disabled:opacity-40"
        >
          Next
          <ChevronRight className="size-4" />
        </Button>
      </div>
    </div>
  );
}
