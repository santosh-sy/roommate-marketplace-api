import type { Metadata, Viewport } from "next";
import "./globals.css";
import { LaunchSignup } from "@/components/launch/launch-signup";

export const metadata: Metadata = {
  title: "Cribby — roommates and homes, together",
  description: "Find compatible roommates, form a group, and discover a home that works for everyone.",
  icons: {
    icon: "/favicon.svg",
    shortcut: "/favicon.svg",
  },
};

export const viewport: Viewport = {
  width: "device-width",
  initialScale: 1,
  viewportFit: "cover",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="en" suppressHydrationWarning>
      <body className="antialiased">{children}<LaunchSignup /></body>
    </html>
  );
}
