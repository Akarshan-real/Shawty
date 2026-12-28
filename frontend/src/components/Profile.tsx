"use client";

import { usePathname, useRouter } from "next/navigation";
import { FileText, Home, Link2, LogOut, Settings } from "lucide-react";
import { startTopProgress } from "@/components/TopProgressBar";
import { toast } from "@/components/ui/toast";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-profile-menu";
import { useAuthStore } from "@/hooks/useZustand";
import { getPfpSrc } from "@/types/Pfp";

export default function Profile() {
  const pathname = usePathname();
  const router = useRouter();
  const user = useAuthStore((state) => state.user);
  const clearAuth = useAuthStore((state) => state.clearAuth);

  if (!user) {
    return null;
  }

  const initial = user.username.charAt(0).toUpperCase();

  const itemClass = (href: string) =>
    `flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm transition-all duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] [&_svg]:!text-current ${
      pathname === href
        ? "bg-white/10 text-white cursor-default focus:bg-white/10 focus:text-white"
        : "text-white/75 cursor-pointer hover:pl-4 focus:bg-white/10 focus:text-white"
    }`;

  const navigateTo = (href: string) => {
    if (pathname === href) {
      return;
    }
    startTopProgress();
    router.push(href);
  };

  const handleLogout = () => {
    startTopProgress();
    clearAuth();
    toast.add({
      type: "info",
      title: "Logged out",
      description: "See you next time!",
    });
    router.push("/");
  };

  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        render={
          <button
            type="button"
            aria-label="Open profile menu"
            title={user.username}
            className={`inline-flex h-9 w-9 items-center justify-center rounded-full overflow-hidden border transition duration-300 cursor-pointer focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-white/40 ${
              pathname.startsWith("/profile")
                ? "border-white drop-shadow-[0_0_6px_white]"
                : "border-white/30 hover:border-white hover:drop-shadow-[0_0_6px_white] data-[popup-open]:border-white data-[popup-open]:drop-shadow-[0_0_6px_white]"
            }`}
          />
        }
      >
        {user.pfp ? (
          <img
            src={getPfpSrc(user.pfp)}
            alt={user.username}
            width={36}
            height={36}
            className="h-full w-full object-cover"
          />
        ) : (
          <span className="text-base text-white">{initial}</span>
        )}
      </DropdownMenuTrigger>

      <DropdownMenuContent
        align="end"
        sideOffset={8}
        className="w-56 rounded-2xl border border-white/15 bg-[#0a0a0a]/95 p-1.5 text-white shadow-2xl ring-0 backdrop-blur-md"
      >
        <div className="px-3 py-2">
          <p className="truncate text-sm font-medium text-white">
            {user.username}
          </p>
          <p className="truncate text-xs text-white/50">{user.email}</p>
        </div>

        <DropdownMenuSeparator className="my-1 bg-white/10" />

        <DropdownMenuGroup>
          {pathname !== "/" && (
            <DropdownMenuItem
              onClick={() => navigateTo("/")}
              className={itemClass("/")}
            >
              <Home className="size-4 shrink-0" />
              Home
            </DropdownMenuItem>
          )}

          <DropdownMenuItem
            onClick={() => navigateTo("/profile/links")}
            className={itemClass("/profile/links")}
          >
            <Link2 className="size-4 shrink-0" />
            Links
          </DropdownMenuItem>

          <DropdownMenuItem
            onClick={() => navigateTo("/profile/settings")}
            className={itemClass("/profile/settings")}
          >
            <Settings className="size-4 shrink-0" />
            Settings
          </DropdownMenuItem>

          {user.role === "ADMIN" && (
            <DropdownMenuItem
              onClick={() => navigateTo("/admin/logs")}
              className={itemClass("/admin/logs")}
            >
              <FileText className="size-4 shrink-0" />
              Logs
            </DropdownMenuItem>
          )}
        </DropdownMenuGroup>

        <DropdownMenuSeparator className="my-1 bg-white/10" />

        <DropdownMenuItem
          variant="destructive"
          onClick={handleLogout}
          className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-red-400 transition-all duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] [&_svg]:!text-current cursor-pointer hover:pl-4 focus:bg-red-500/10 focus:text-red-300"
        >
          <LogOut className="size-4 shrink-0" />
          Log out
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
