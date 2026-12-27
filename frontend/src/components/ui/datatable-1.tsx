"use client";

import { useEffect, useMemo, useState } from "react";
import { Check, ChevronDown, Copy, ExternalLink, Trash2 } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Swirling } from "@/components/swirling";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-profile-menu";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";

import { Datatable1Pagination } from "@/components/ui/datatable-1-utils/datatable-1-pagination";
import { Datatable1Toolbar } from "@/components/ui/datatable-1-utils/datatable-1-toolbar";
import type { LinkResponse } from "@/lib/api";

const ITEMS_PER_PAGE = 6;
const EXPIRING_SOON_MS = 12 * 60 * 60 * 1000;

const HEAD_CLASS =
  "p-4 font-medium text-xs text-white/60 uppercase tracking-wider";

interface Datatable1Props {
  links: LinkResponse[];
  loading?: boolean;
  deletingCode?: string | null;
  onDelete?: (shortCode: string) => void | Promise<void>;
}

function formatDate(iso: string | null): string {
  if (!iso) {
    return "Never";
  }
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return date.toLocaleString(undefined, {
    month: "short",
    day: "numeric",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function getLinkStatus(expiresAt: string | null): {
  label: string;
  className: string;
} {
  if (!expiresAt) {
    return {
      label: "Active",
      className: "border-emerald-500/40 bg-emerald-500/10 text-emerald-300",
    };
  }
  const expiryMs = new Date(expiresAt).getTime();
  const remaining = expiryMs - Date.now();
  if (remaining <= 0) {
    return {
      label: "Expired",
      className: "border-red-500/40 bg-red-500/10 text-red-300",
    };
  }
  if (remaining <= EXPIRING_SOON_MS) {
    return {
      label: "Expiring Soon",
      className: "border-amber-500/40 bg-amber-500/10 text-amber-300",
    };
  }
  return {
    label: "Active",
    className: "border-emerald-500/40 bg-emerald-500/10 text-emerald-300",
  };
}

export function Datatable1({
  links,
  loading = false,
  deletingCode = null,
  onDelete,
}: Datatable1Props) {
  const [currentPage, setCurrentPage] = useState(1);
  const [search, setSearch] = useState("");
  const [copiedCode, setCopiedCode] = useState<string | null>(null);

  const filteredLinks = useMemo(() => {
    const query = search.trim().toLowerCase();
    if (!query) {
      return links;
    }
    return links.filter(
      (link) =>
        link.shortCode.toLowerCase().includes(query) ||
        link.shortUrl.toLowerCase().includes(query) ||
        link.longUrl.toLowerCase().includes(query),
    );
  }, [links, search]);

  const totalPages = Math.max(1, Math.ceil(filteredLinks.length / ITEMS_PER_PAGE));

  useEffect(() => {
    if (currentPage > totalPages) {
      setCurrentPage(totalPages);
    }
  }, [currentPage, totalPages]);

  const handleSearchChange = (value: string) => {
    setSearch(value);
    setCurrentPage(1);
  };

  const currentLinks = filteredLinks.slice(
    (currentPage - 1) * ITEMS_PER_PAGE,
    currentPage * ITEMS_PER_PAGE,
  );

  const handleCopy = async (link: LinkResponse) => {
    try {
      await navigator.clipboard.writeText(link.shortUrl);
      setCopiedCode(link.shortCode);
      setTimeout(() => {
        setCopiedCode((prev) => (prev === link.shortCode ? null : prev));
      }, 1500);
    } catch {
      // Clipboard API may fail outside secure context; silently ignore.
    }
  };

  return (
    <div className="w-full flex flex-col gap-6">
      <Card className="pb-0 gap-0 rounded-3xl border border-white/15 bg-[rgba(135,135,135,0.13)] text-white ring-0">
        <CardHeader className="border-b border-white/10 gap-0">
          <Datatable1Toolbar
            search={search}
            onSearchChange={handleSearchChange}
            totalCount={filteredLinks.length}
          />
        </CardHeader>
        <CardContent className="p-0">
          <Table>
            <TableHeader>
              <TableRow className="border-white/10 bg-black/30 hover:bg-black/30">
                <TableHead className={HEAD_CLASS}>Short Link</TableHead>
                <TableHead className={HEAD_CLASS}>Destination</TableHead>
                <TableHead className={HEAD_CLASS}>Created</TableHead>
                <TableHead className={HEAD_CLASS}>Expires</TableHead>
                <TableHead className={HEAD_CLASS}>Status</TableHead>
                <TableHead className={HEAD_CLASS}>Actions</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                Array.from({ length: 5 }).map((_, index) => (
                  <TableRow
                    key={`skeleton-${index}`}
                    className="border-white/10 hover:bg-transparent"
                  >
                    <TableCell className="p-4">
                      <div className="flex items-center gap-2">
                        <Skeleton className="h-4 w-12" />
                        <Skeleton className="h-7 w-7 rounded-md" />
                      </div>
                    </TableCell>
                    <TableCell className="p-4">
                      <Skeleton className="h-4 w-56 max-w-full" />
                    </TableCell>
                    <TableCell className="p-4">
                      <Skeleton className="h-3.5 w-28" />
                    </TableCell>
                    <TableCell className="p-4">
                      <Skeleton className="h-3.5 w-28" />
                    </TableCell>
                    <TableCell className="p-4">
                      <Skeleton className="h-5 w-16 rounded-full" />
                    </TableCell>
                    <TableCell className="p-4">
                      <Skeleton className="h-8 w-22 rounded-lg" />
                    </TableCell>
                  </TableRow>
                ))
              ) : currentLinks.length === 0 ? (
                <TableRow className="border-white/10 hover:bg-transparent">
                  <TableCell colSpan={6} className="p-8 text-center text-white/60">
                    {links.length === 0
                      ? "No shortened links yet. Create one from the home page."
                      : "No links match your search."}
                  </TableCell>
                </TableRow>
              ) : (
                currentLinks.map((link) => {
                  const status = getLinkStatus(link.expiresAt);
                  const isCopied = copiedCode === link.shortCode;
                  const isDeleting = deletingCode === link.shortCode;

                  return (
                    <TableRow
                      key={link.id}
                      className="border-white/10 transition-colors duration-200 ease-out hover:bg-white/[0.03] has-aria-expanded:bg-transparent data-[state=selected]:bg-transparent"
                    >
                      <TableCell className="p-4">
                        <div className="flex items-center gap-2">
                          <a
                            href={link.shortUrl}
                            target="_blank"
                            rel="noreferrer"
                            className="font-mono text-sm text-white hover:underline"
                          >
                            /{link.shortCode}
                          </a>
                          <button
                            type="button"
                            onClick={() => handleCopy(link)}
                            aria-label={`Copy ${link.shortUrl}`}
                            className="inline-flex h-7 w-7 items-center justify-center rounded-md border border-white/15 text-white/70 hover:border-white/40 hover:text-white cursor-pointer transition"
                          >
                            {isCopied ? (
                              <Check className="size-3.5 text-emerald-400" />
                            ) : (
                              <Copy className="size-3.5" />
                            )}
                          </button>
                        </div>
                      </TableCell>

                      <TableCell className="p-4 max-w-xs">
                        <a
                          href={link.longUrl}
                          target="_blank"
                          rel="noreferrer"
                          title={link.longUrl}
                          className="block truncate text-sm text-white/80 hover:text-white hover:underline"
                        >
                          {link.longUrl}
                        </a>
                      </TableCell>

                      <TableCell className="p-4 text-xs text-white/60 whitespace-nowrap">
                        {formatDate(link.createdAt)}
                      </TableCell>

                      <TableCell className="p-4 text-xs text-white/60 whitespace-nowrap">
                        {formatDate(link.expiresAt)}
                      </TableCell>

                      <TableCell className="p-4">
                        <Badge
                          variant="outline"
                          className={`px-2.5 py-0.5 font-medium ${status.className}`}
                        >
                          {status.label}
                        </Badge>
                      </TableCell>

                      <TableCell className="p-4">
                        <DropdownMenu>
                          <DropdownMenuTrigger
                            render={
                              <button
                                type="button"
                                disabled={isDeleting}
                                className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-white/15 bg-black/40 px-3 text-xs text-white hover:border-white/40 hover:bg-white/10 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-white/40 data-[popup-open]:bg-white/10 data-[state=open]:bg-white/10 disabled:opacity-60 cursor-pointer transition"
                              />
                            }
                          >
                            {isDeleting ? (
                              <>
                                <Swirling className="size-3.5 shrink-0" />
                                Deleting...
                              </>
                            ) : (
                              <>
                                Actions
                                <ChevronDown className="size-3.5" />
                              </>
                            )}
                          </DropdownMenuTrigger>
                          <DropdownMenuContent
                            align="end"
                            className="w-48 border-white/15 bg-[#111111] text-white"
                          >
                            <DropdownMenuGroup>
                              <DropdownMenuItem
                                onClick={() => handleCopy(link)}
                                className="cursor-pointer whitespace-nowrap py-2 focus:bg-white/10 focus:text-white"
                              >
                                <Copy className="size-4 shrink-0" />
                                {isCopied ? "Copied!" : "Copy Short URL"}
                              </DropdownMenuItem>
                              <DropdownMenuItem
                                onClick={() =>
                                  window.open(link.shortUrl, "_blank", "noopener,noreferrer")
                                }
                                className="cursor-pointer whitespace-nowrap py-2 focus:bg-white/10 focus:text-white"
                              >
                                <ExternalLink className="size-4 shrink-0" />
                                Open Short URL
                              </DropdownMenuItem>
                              {onDelete && (
                                <DropdownMenuItem
                                  disabled={isDeleting}
                                  onClick={() => onDelete(link.shortCode)}
                                  className="text-red-400 cursor-pointer whitespace-nowrap py-2 focus:bg-red-500/15 focus:text-red-300"
                                >
                                  {isDeleting ? (
                                    <>
                                      <Swirling className="size-4 shrink-0" />
                                      Deleting...
                                    </>
                                  ) : (
                                    <>
                                      <Trash2 className="size-4 shrink-0" />
                                      Delete
                                    </>
                                  )}
                                </DropdownMenuItem>
                              )}
                            </DropdownMenuGroup>
                          </DropdownMenuContent>
                        </DropdownMenu>
                      </TableCell>
                    </TableRow>
                  );
                })
              )}
            </TableBody>
          </Table>

          <Datatable1Pagination
            page={currentPage}
            pageSize={ITEMS_PER_PAGE}
            total={filteredLinks.length}
            onPageChange={setCurrentPage}
          />
        </CardContent>
      </Card>
    </div>
  );
}

export default Datatable1;
