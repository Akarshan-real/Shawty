"use client"

import type { ComponentPropsWithRef } from "react";

const Input = ({ className, ...props }: ComponentPropsWithRef<"input">) => {
    return (
        <input
            type="text"
            placeholder="Enter your url..."
            className={className ?? "rounded-xl outline-offset-2 outline-gray-200 w-full"}
            {...props}
        />
    );
};

export default Input;
