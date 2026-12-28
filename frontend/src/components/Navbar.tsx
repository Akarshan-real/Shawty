"use client"

import Link from "next/link";
import { usePathname } from "next/navigation";
import Profile from "@/components/Profile";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuthStore } from "@/hooks/useZustand";

const Navbar = ({ className = "" }: { className?: string }) => {
    const pathname = usePathname();
    const user = useAuthStore((state) => state.user);
    const accessToken = useAuthStore((state) => state.accessToken);
    const hasHydrated = useAuthStore((state) => state.hasHydrated);

    const loggedIn = hasHydrated && Boolean(user && accessToken);

    const glow = "hover:drop-shadow-[0_0_6px_white]";

    const linkClass = (href: string) =>
        pathname === href
            ? "px-3 py-1 text-white cursor-text select-text"
            : `px-3 py-1 cursor-pointer hover:text-white duration-300 ease-in-out ${glow}`;

    return (
        <nav className={`fixed top-4 sm:top-5 left-0 right-0 z-50 text-white/70 text-lg sm:text-2xl w-full flex items-center justify-between h-10 px-4 sm:px-5 ${className}`}>
            <Link
                href="/"
                aria-current={pathname === "/" ? "page" : undefined}
                onClick={(e) => {
                    if (pathname === "/") e.preventDefault();
                }}
                className={`${linkClass("/")} text-xl sm:text-2xl`}
            >
                Shawty
            </Link>

            {!hasHydrated ? (
                <div className="flex items-center">
                    <Skeleton className="h-9 w-9 rounded-full" />
                </div>
            ) : !loggedIn ? (
                <div className="flex items-center gap-4">
                    <Link
                        href="/login"
                        aria-current={pathname === "/login" ? "page" : undefined}
                        onClick={(e) => {
                            if (pathname === "/login") e.preventDefault();
                        }}
                        className={linkClass("/login")}
                    >
                        Log In
                    </Link>

                    <Link
                        href="/signup"
                        aria-current={pathname === "/signup" ? "page" : undefined}
                        onClick={(e) => {
                            if (pathname === "/signup") e.preventDefault();
                        }}
                        className={linkClass("/signup")}
                    >
                        Sign Up
                    </Link>
                </div>
            ) : (
                <div className="flex items-center">
                    <Profile />
                </div>
            )}
        </nav>
    );
};

export default Navbar;
