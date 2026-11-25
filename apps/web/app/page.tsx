"use client";

import Image from "next/image";
import { FormEvent, useCallback, useEffect, useRef, useState } from "react";
import {
  Building2, ChevronDown, Globe2, Home, KeyRound,
  LoaderCircle, LockKeyhole, LogOut, Mail, MessageCircle, Monitor,
  Moon, Palette, Settings2,
  ShieldCheck, Sparkles, Sun, UserRound, UsersRound, X,
} from "lucide-react";
import { toast } from "sonner";

import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import {
  Dialog, DialogContent, DialogDescription, DialogFooter,
  DialogHeader, DialogTitle, DialogTrigger,
} from "@/components/ui/dialog";
import {
  DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { PublicListings } from "@/components/public-listings";
import { LandlordOverview } from "@/components/landlord-overview";
import { OwnerListings } from "@/components/owner-listings";
import { PropertyManagement } from "@/components/property-management";
import { ConversationsView } from "@/components/conversations";
import { RoommateProfiles } from "@/components/roommate-profiles";
import { RoommateGroups } from "@/components/roommate-groups";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Textarea } from "@/components/ui/textarea";
import { Toaster } from "@/components/ui/sonner";
import {
  changePassword, getApiBaseUrl, login, logout, register, restoreSession,
  validateRegistrationPasswords,
  type CribbyUser,
} from "@/lib/auth";
import { getMyProfile, updateMyProfile, type UpdateProfilePayload } from "@/lib/profile";
import {
  isLanguageCode, languageDirection, languages, translate,
  type LanguageCode, type ThemeMode, type TranslationKey,
} from "@/lib/preferences";
import {
  isUrlView, readCurrentView, subscribeToHistoryViews, writeViewToHistory,
  type UrlView,
} from "@/lib/navigation";

type StudentTab = "overview" | "homes" | "roommates" | "messages" | "profile" | "settings";
type AppTab = StudentTab | "properties" | "listings";

type NavItem = {
  value: AppTab;
  labelKey: TranslationKey;
  mobileLabelKey?: TranslationKey;
  icon: typeof Home;
};

const studentNav: readonly NavItem[] = [
  { value: "overview", labelKey: "overview", mobileLabelKey: "mobileHome", icon: Home },
  { value: "homes", labelKey: "homes", mobileLabelKey: "mobileSearch", icon: Building2 },
  { value: "roommates", labelKey: "roommates", mobileLabelKey: "mobileMates", icon: UsersRound },
  { value: "messages", labelKey: "messages", mobileLabelKey: "mobileChats", icon: MessageCircle },
  { value: "profile", labelKey: "profile", icon: UserRound },
  { value: "settings", labelKey: "settings", icon: Settings2 },
];

const landlordNav: readonly NavItem[] = [
  { value: "overview", labelKey: "overview", mobileLabelKey: "mobileHome", icon: Home },
  { value: "properties", labelKey: "properties", mobileLabelKey: "mobileUnits", icon: Building2 },
  { value: "listings", labelKey: "listings", icon: KeyRound },
  { value: "messages", labelKey: "messages", mobileLabelKey: "mobileChats", icon: MessageCircle },
  { value: "profile", labelKey: "profile", icon: UserRound },
  { value: "settings", labelKey: "settings", icon: Settings2 },
];

function canOpenTab(tab: AppTab, user: CribbyUser): boolean {
  return (user.userType === "LANDLORD" ? landlordNav : studentNav).some((item) => item.value === tab);
}

type ModelContext = {
  registerTool: (tool: {
    name: string; title: string; description: string; inputSchema: object;
    annotations?: { readOnlyHint?: boolean; untrustedContentHint?: boolean };
    execute: (input: Record<string, unknown>) => unknown;
  }, options?: { signal?: AbortSignal }) => void | Promise<void>;
};

export default function HomePage() {
  const [authUser, setAuthUser] = useState<CribbyUser | null>(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [authRestoreError, setAuthRestoreError] = useState("");
  const [activeTab, setActiveTab] = useState<AppTab>("overview");
  const [preferredConversationId, setPreferredConversationId] = useState<number | null>(null);
  const [language, setLanguage] = useState<LanguageCode>("en");
  const [theme, setTheme] = useState<ThemeMode>("system");
  const [preferencesLoaded, setPreferencesLoaded] = useState(false);
  const [search, setSearch] = useState(() => typeof window === "undefined" ? "" : new URL(window.location.href).searchParams.get("keyword") ?? "");

  const t = (key: TranslationKey) => translate(language, key);
  const nav = (authUser?.userType === "LANDLORD" ? landlordNav : studentNav).map((item) => ({
    ...item,
    label: t(item.labelKey),
    mobileLabel: t(item.mobileLabelKey ?? item.labelKey),
  }));

  const navigateToTab = useCallback((tab: AppTab, mode: "push" | "replace" = "push") => {
    if (authUser && !canOpenTab(tab, authUser)) tab = "overview";
    if (isUrlView(tab)) writeViewToHistory(tab, mode);
    setActiveTab(tab);
  }, [authUser]);

  useEffect(() => {
    if (authUser && !canOpenTab(activeTab, authUser)) {
      writeViewToHistory("overview", "replace");
    }
  }, [activeTab, authUser]);

  const loadSession = useCallback(async () => {
    const result = await restoreSession();
    if (result.status === "authenticated") setAuthUser(result.auth.user);
    if (result.status === "anonymous") setAuthUser(null);
    if (result.status === "recoverable-error") setAuthRestoreError(result.message);
    setAuthLoading(false);
  }, []);

  useEffect(() => {
    queueMicrotask(() => void loadSession());
  }, [loadSession]);

  useEffect(() => {
    const applyUrlView = (view: UrlView) => {
      setActiveTab(view);
    };
    applyUrlView(readCurrentView());
    return subscribeToHistoryViews(applyUrlView);
  }, []);

  useEffect(() => {
    let active = true;
    queueMicrotask(() => {
      if (!active) return;
      const savedLanguage = localStorage.getItem("cribby.language");
      const savedTheme = localStorage.getItem("cribby.theme");
      if (savedLanguage && isLanguageCode(savedLanguage)) setLanguage(savedLanguage);
      if (savedTheme === "light" || savedTheme === "dark") setTheme(savedTheme);
      setPreferencesLoaded(true);
    });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!preferencesLoaded) return;
    localStorage.setItem("cribby.language", language);
    document.documentElement.lang = language;
    document.documentElement.dir = languageDirection(language);
  }, [language, preferencesLoaded]);

  useEffect(() => {
    const media = window.matchMedia("(prefers-color-scheme: dark)");
    const applyTheme = () => {
      const resolvedTheme = theme === "system" ? (media.matches ? "dark" : "light") : theme;
      document.documentElement.classList.toggle("dark", resolvedTheme === "dark");
      document.documentElement.classList.toggle("light", resolvedTheme === "light");
      document.documentElement.style.colorScheme = resolvedTheme;
    };
    if (preferencesLoaded) localStorage.setItem("cribby.theme", theme);
    applyTheme();
    media.addEventListener("change", applyTheme);
    return () => media.removeEventListener("change", applyTheme);
  }, [preferencesLoaded, theme]);

  useEffect(() => {
    if (!authUser || authUser.userType === "LANDLORD") return;
    const context = (document as Document & { modelContext?: ModelContext }).modelContext;
    if (!context?.registerTool) return;
    const lifecycle = new AbortController();
    const register = async () => {
      await context.registerTool({
        name: "search_cribby_homes",
        title: "Search Cribby homes",
        description: "Search visible Cribby housing results by keyword and optional maximum monthly rent.",
        inputSchema: { type: "object", properties: { query: { type: "string" }, maxRent: { type: "number" } }, additionalProperties: false },
        annotations: { readOnlyHint: true, untrustedContentHint: false },
        execute(input) {
          const query = typeof input.query === "string" ? input.query : "";
          navigateToTab("homes"); setSearch(query);
          return { opened: true, query, maxRent: typeof input.maxRent === "number" ? input.maxRent : undefined };
        },
      }, { signal: lifecycle.signal });
    };
    void register().catch(() => undefined);
    return () => lifecycle.abort();
  }, [authUser, navigateToTab]);

  if (authLoading || authRestoreError) {
    return <LoadingScreen error={authRestoreError} onRetry={() => {
      setAuthLoading(true);
      setAuthRestoreError("");
      void loadSession();
    }} />;
  }

  if (!authUser) {
    return <AuthScreen onAuthenticated={setAuthUser} />;
  }

  const visibleTab = canOpenTab(activeTab, authUser) ? activeTab : "overview";
  const isLandlord = authUser.userType === "LANDLORD";

  function signOut() {
    void logout();
    setAuthUser(null);
    setPreferredConversationId(null);
    navigateToTab("overview", "replace");
  }

  return (
    <main className="min-h-screen bg-background text-foreground">
      <Toaster position="top-center" richColors />
      <Header user={authUser} t={t} onOpenOverview={() => navigateToTab("overview")} onOpenProfile={() => navigateToTab("profile")} onOpenSettings={() => navigateToTab("settings")} onSignOut={signOut} />

      <Tabs value={visibleTab} onValueChange={(value) => navigateToTab(value as AppTab)} className="mx-auto max-w-[1440px] gap-0 lg:grid lg:grid-cols-[236px_minmax(0,1fr)]">
        <Sidebar nav={nav} activeTab={visibleTab} t={t} isLandlord={isLandlord} onChange={navigateToTab} />
        <section id="main" className="min-w-0 px-4 py-7 pb-28 sm:px-6 sm:py-10 lg:px-10 lg:pb-12 xl:px-14">
          <>
              <TabsContent value="overview">{isLandlord ? <LandlordOverview firstName={authUser.firstName} onNavigate={navigateToTab} /> : <StudentOverview firstName={authUser.firstName} onNavigate={navigateToTab} />}</TabsContent>
              {!isLandlord && <TabsContent value="homes"><PublicListings search={search} setSearch={setSearch} userId={authUser.id} onOpenConversation={(conversationId) => { setPreferredConversationId(conversationId); navigateToTab("messages"); }} /></TabsContent>}
              {isLandlord && <TabsContent value="properties"><PropertyManagement /></TabsContent>}
              {isLandlord && <TabsContent value="listings"><OwnerListings /></TabsContent>}
              {!isLandlord && <TabsContent value="roommates"><RoommatesView currentUserId={authUser.id} /></TabsContent>}
              <TabsContent value="messages"><ConversationsView key={preferredConversationId ?? "inbox"} userId={authUser.id} preferredConversationId={preferredConversationId} /></TabsContent>
              <TabsContent value="profile"><ProfileView user={authUser} onUserUpdated={setAuthUser} onSignedOut={() => { setAuthUser(null); setPreferredConversationId(null); }} /></TabsContent>
              <TabsContent value="settings"><SettingsView language={language} theme={theme} t={t} onLanguageChange={setLanguage} onThemeChange={setTheme} /></TabsContent>
          </>
        </section>
        <MobileNav nav={nav} />
      </Tabs>
    </main>
  );
}

function LoadingScreen({ error, onRetry }: { error?: string; onRetry?: () => void }) {
  return <main className="grid min-h-screen place-items-center bg-background px-4"><div className="max-w-md text-center">{error ? <><ShieldCheck className="mx-auto size-7 text-primary" /><h1 className="mt-4 text-lg font-semibold">We could not restore your session.</h1><p className="mt-2 text-sm leading-6 text-muted-foreground">{error}</p><Button className="mt-5 rounded-full" onClick={onRetry}>Try again</Button></> : <div className="flex items-center gap-3 text-sm font-medium text-muted-foreground"><LoaderCircle className="size-5 animate-spin text-primary" />Opening Cribby securely…</div>}</div></main>;
}

function AuthScreen({ onAuthenticated }: { onAuthenticated: (user: CribbyUser) => void }) {
  const [mode, setMode] = useState<"login" | "register">("login");
  const [registrationRole, setRegistrationRole] = useState<CribbyUser["userType"]>("STUDENT");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");

  async function submitLogin(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError("");
    const data = new FormData(event.currentTarget);
    try {
      const auth = await login(String(data.get("email")), String(data.get("password")));
      onAuthenticated(auth.user);
      toast.success(`Welcome back, ${auth.user.firstName}`);
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Unable to sign in. Check the local API and try again.");
    } finally {
      setSubmitting(false);
    }
  }

  async function submitRegistration(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError("");
    const data = new FormData(event.currentTarget);
    const password = String(data.get("password"));
    const validationError = validateRegistrationPasswords(password, String(data.get("confirmPassword")));
    if (validationError) {
      setError(validationError);
      setSubmitting(false);
      return;
    }

    try {
      const auth = await register({
        firstName: String(data.get("firstName")),
        lastName: String(data.get("lastName")),
        email: String(data.get("email")),
        password,
        universityName: registrationRole === "LANDLORD" ? undefined : String(data.get("universityName")),
        userType: String(data.get("userType")) as CribbyUser["userType"],
      });
      onAuthenticated(auth.user);
      toast.success("Your Cribby account is ready");
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Unable to create your account. Check the local API and try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="min-h-screen bg-[radial-gradient(circle_at_14%_10%,#e9f1ff_0,transparent_34%),linear-gradient(180deg,#fafcff,#f4f6f9)] px-4 py-8 text-foreground dark:bg-[radial-gradient(circle_at_14%_10%,#14264a_0,transparent_34%),linear-gradient(180deg,#0b0d12,#11151d)] sm:grid sm:place-items-center sm:py-12">
      <Toaster position="top-center" richColors />
      <section className="mx-auto grid w-full max-w-5xl overflow-hidden rounded-[28px] border border-white/80 bg-white/92 shadow-[0_34px_100px_rgba(15,23,42,.12)] backdrop-blur-xl dark:border-white/10 dark:bg-card/95 lg:grid-cols-[.9fr_1.1fr]">
        <div className="relative hidden min-h-[680px] overflow-hidden bg-zinc-950 p-10 text-white lg:flex lg:flex-col lg:justify-between">
          <Image src="/images/cribby-columbus-apartment.png" alt="A welcoming apartment near campus" fill priority className="object-cover opacity-60" sizes="420px" />
          <div className="absolute inset-0 bg-[linear-gradient(180deg,rgba(7,15,31,.38),rgba(7,15,31,.92))]" />
          <div className="relative flex items-center gap-3"><span className="grid size-10 place-items-center rounded-2xl bg-white text-primary"><Home className="size-5" /></span><span className="text-xl font-semibold tracking-[-.03em]">Cribby</span></div>
          <div className="relative"><Badge className="border-white/20 bg-white/12 text-white" variant="outline"><ShieldCheck />Private local testing</Badge><h1 className="mt-5 text-4xl font-semibold leading-tight tracking-[-.055em]">Roommates and homes.<br />One secure account.</h1><p className="mt-4 max-w-sm text-sm leading-6 text-zinc-300">Create your profile, form a roommate group, and find a home that works for everyone.</p></div>
        </div>
        <div className="p-6 sm:p-10 lg:p-12">
          <div className="flex items-center gap-2 lg:hidden"><span className="grid size-9 place-items-center rounded-xl bg-primary text-white"><Home className="size-4.5" /></span><span className="font-semibold">Cribby</span></div>
          <div className="mt-8 lg:mt-0"><p className="text-sm font-medium text-primary">Welcome to Cribby</p><h2 className="mt-2 text-3xl font-semibold tracking-[-.045em]">{mode === "login" ? "Sign in to your account." : "Create your account."}</h2><p className="mt-2 text-sm leading-6 text-muted-foreground">{mode === "login" ? "Use the email and password registered with Cribby." : "Your email acts as your username. Passwords are hashed by the API before storage."}</p></div>
          <div className="mt-7 grid grid-cols-2 rounded-xl bg-secondary p-1" role="tablist" aria-label="Authentication mode"><button type="button" role="tab" aria-selected={mode === "login"} onClick={() => { setMode("login"); setError(""); }} className={`h-10 rounded-lg text-sm font-medium transition ${mode === "login" ? "bg-card text-foreground shadow-sm" : "text-muted-foreground"}`}>Sign in</button><button type="button" role="tab" aria-selected={mode === "register"} onClick={() => { setMode("register"); setError(""); }} className={`h-10 rounded-lg text-sm font-medium transition ${mode === "register" ? "bg-card text-foreground shadow-sm" : "text-muted-foreground"}`}>Create account</button></div>
          {mode === "login" ? (
            <form className="mt-7 space-y-5" onSubmit={submitLogin}>
              <AuthField label="Email address" name="email" type="email" autoComplete="email" placeholder="you@university.edu" icon={<Mail />} />
              <AuthField label="Password" name="password" type="password" autoComplete="current-password" minLength={8} placeholder="Your password" icon={<LockKeyhole />} />
              <AuthError message={error} />
              <Button disabled={submitting} className="h-12 w-full rounded-full text-base">{submitting ? <><LoaderCircle className="animate-spin" />Signing in…</> : "Sign in"}</Button>
            </form>
          ) : (
            <form className="mt-7 grid gap-4 sm:grid-cols-2" onSubmit={submitRegistration}>
              <AuthField label="First name" name="firstName" autoComplete="given-name" minLength={2} placeholder="Jordan" />
              <AuthField label="Last name" name="lastName" autoComplete="family-name" minLength={2} placeholder="Lee" />
              <div className="sm:col-span-2"><AuthField label="Email address" name="email" type="email" autoComplete="email" placeholder="you@university.edu" icon={<Mail />} /></div>
              <div>
                <Label htmlFor="userType">I am a</Label>
                <select id="userType" name="userType" value={registrationRole} onChange={(event) => setRegistrationRole(event.target.value as CribbyUser["userType"])} className="mt-2 h-11 w-full rounded-xl border border-input bg-background px-3 text-sm outline-none focus-visible:ring-2 focus-visible:ring-ring">
                  <option value="STUDENT">Current student</option>
                  <option value="INCOMING_STUDENT">Incoming student</option>
                  <option value="ALUMNI">Alumni</option>
                  <option value="OTHER">Other</option>
                  <option value="LANDLORD">Landlord or property manager</option>
                </select>
              </div>
              {registrationRole === "LANDLORD" ? <p className="self-end pb-2 text-sm text-muted-foreground">Manage properties and keep listing availability current.</p> : <AuthField label="University" name="universityName" autoComplete="organization" placeholder="Ohio State" />}
              <AuthField label="Password" name="password" type="password" autoComplete="new-password" minLength={12} placeholder="12+ characters" icon={<LockKeyhole />} />
              <AuthField label="Confirm password" name="confirmPassword" type="password" autoComplete="new-password" minLength={12} placeholder="Repeat password" icon={<LockKeyhole />} />
              <div className="sm:col-span-2"><AuthError message={error} /><Button disabled={submitting} className="mt-1 h-12 w-full rounded-full text-base">{submitting ? <><LoaderCircle className="animate-spin" />Creating account…</> : "Create account"}</Button></div>
            </form>
          )}
          <div className="mt-7 flex items-start gap-2 rounded-xl border border-border bg-secondary/50 p-3 text-xs leading-5 text-muted-foreground"><ShieldCheck className="mt-0.5 size-4 shrink-0 text-primary" /><span>Connected to the Spring API at <code className="font-medium text-foreground">{getApiBaseUrl()}</code>. Authentication is rate-limited and passwords are BCrypt-hashed by the server.</span></div>
        </div>
      </section>
    </main>
  );
}

function AuthField({ label, name, type = "text", autoComplete, placeholder, minLength, icon }: { label: string; name: string; type?: string; autoComplete?: string; placeholder?: string; minLength?: number; icon?: React.ReactNode }) {
  return <div><Label htmlFor={name}>{label}</Label><div className="relative mt-2">{icon && <span className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground [&>svg]:size-4">{icon}</span>}<Input id={name} name={name} required type={type} autoComplete={autoComplete} placeholder={placeholder} minLength={minLength} className={`h-11 rounded-xl ${icon ? "pl-10" : ""}`} /></div></div>;
}

function AuthError({ message }: { message: string }) {
  return <p className={`rounded-xl border border-destructive/20 bg-destructive/5 px-3 py-2 text-sm text-destructive ${message ? "block" : "hidden"}`} role="alert" aria-live="polite">{message}</p>;
}

function Header({ user, t, onOpenOverview, onOpenProfile, onOpenSettings, onSignOut }: { user: CribbyUser; t: (key: TranslationKey) => string; onOpenOverview: () => void; onOpenProfile: () => void; onOpenSettings: () => void; onSignOut: () => void }) {
  const initials = `${user.firstName[0] ?? ""}${user.lastName[0] ?? ""}`.toUpperCase();
  return (
    <header className="sticky top-0 z-40 border-b border-white/60 bg-background/78 backdrop-blur-2xl supports-[backdrop-filter]:bg-background/68">
      <div className="mx-auto flex h-16 max-w-[1440px] items-center gap-3 px-4 sm:px-6 lg:px-8">
        <button type="button" className="flex items-center gap-2.5" onClick={onOpenOverview} aria-label="Cribby overview">
          <span className="grid size-9 place-items-center rounded-xl bg-primary text-primary-foreground shadow-sm"><Home className="size-4.5" strokeWidth={2.4} /></span>
          <span className="text-[1.05rem] font-semibold tracking-[-0.03em]">Cribby</span>
        </button>
        <div className="ml-auto" />
        <DropdownMenu>
          <DropdownMenuTrigger asChild><button className="flex min-h-11 items-center gap-2 rounded-full px-1.5 text-sm font-medium hover:bg-secondary" type="button"><Avatar className="size-8"><AvatarFallback className="bg-primary text-xs font-semibold text-primary-foreground">{initials}</AvatarFallback></Avatar><span className="hidden sm:inline">{user.firstName} {user.lastName}</span><ChevronDown className="size-3.5 text-muted-foreground" /></button></DropdownMenuTrigger>
          <DropdownMenuContent align="end" className="w-56 rounded-xl p-2"><DropdownMenuLabel><span className="block truncate">{user.email}</span></DropdownMenuLabel><DropdownMenuSeparator /><DropdownMenuItem onClick={onOpenProfile}><UserRound />{t("profile")}</DropdownMenuItem><DropdownMenuItem onClick={onOpenSettings}><Settings2 />{t("settings")}</DropdownMenuItem><DropdownMenuSeparator /><DropdownMenuItem onClick={onSignOut}><LogOut />{t("signOut")}</DropdownMenuItem></DropdownMenuContent>
        </DropdownMenu>
      </div>
    </header>
  );
}

function Sidebar({ nav, activeTab, t, isLandlord, onChange }: { nav: readonly { value: AppTab; label: string; mobileLabel: string; icon: typeof Home }[]; activeTab: AppTab; t: (key: TranslationKey) => string; isLandlord: boolean; onChange: (tab: AppTab) => void }) {
  return (
    <aside className="hidden min-h-[calc(100vh-4rem)] border-r border-border/70 px-5 py-8 lg:block">
      <p className="px-3 text-xs font-semibold uppercase tracking-[0.14em] text-muted-foreground">{t(isLandlord ? "managerWorkspace" : "studentWorkspace")}</p>
      <nav className="mt-4 space-y-1" aria-label="Workspace navigation">
        {nav.map((item) => (
          <button key={item.value} type="button" onClick={() => onChange(item.value as AppTab)} className={`flex min-h-11 w-full items-center gap-2 rounded-xl px-3 text-sm font-medium transition active:scale-[.98] ${activeTab === item.value ? "bg-primary text-primary-foreground shadow-sm" : "text-muted-foreground hover:bg-secondary hover:text-foreground"}`}>
            <item.icon className="size-[18px]" />{item.label}
          </button>
        ))}
      </nav>
      <Card className="mt-10 gap-3 border-0 bg-[linear-gradient(145deg,#0b54d2,#2563eb)] p-5 text-white shadow-[0_18px_45px_rgba(29,78,216,.22)]">
        <div className="flex items-center gap-2 text-sm font-semibold"><UserRound className="size-4" />Account profile</div>
        <p className="text-sm leading-6 text-blue-100">Review your profile for the verification badges actually issued to your account.</p>
      </Card>
    </aside>
  );
}

function MobileNav({ nav }: { nav: readonly { value: AppTab; label: string; mobileLabel: string; icon: typeof Home }[] }) {
  return (
    <TabsList className="fixed inset-x-0 bottom-0 z-40 flex h-auto group-data-[orientation=horizontal]/tabs:h-auto w-full items-center justify-around rounded-none border-x-0 border-b-0 border-t border-white/70 bg-background/95 px-1.5 pt-1.5 pb-[calc(env(safe-area-inset-bottom,0px)_+_0.375rem)] shadow-[0_-14px_50px_rgba(15,23,42,.16)] backdrop-blur-2xl lg:hidden">
      {nav.map((item) => (
        <TabsTrigger key={item.value} value={item.value} aria-label={item.label} className="flex min-h-12 min-w-0 flex-1 flex-col gap-0.5 rounded-xl px-0.5 text-[10px] after:hidden data-[state=active]:bg-primary data-[state=active]:text-primary-foreground sm:min-w-12 sm:px-1 sm:text-[11px]">
          <item.icon className="size-[18px]" /><span className="max-w-full truncate">{item.mobileLabel}</span>
        </TabsTrigger>
      ))}
    </TabsList>
  );
}

function PageHeading({ eyebrow, title, copy, action }: { eyebrow: string; title: string; copy: string; action?: React.ReactNode }) {
  return (
    <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
      <div><p className="text-sm font-medium text-primary">{eyebrow}</p><h1 className="mt-1 text-3xl font-semibold tracking-[-0.04em] sm:text-4xl">{title}</h1><p className="mt-2 max-w-2xl text-base leading-7 text-muted-foreground">{copy}</p></div>{action}
    </div>
  );
}

function StudentOverview({ firstName, onNavigate }: { firstName: string; onNavigate: (tab: StudentTab) => void }) {
  return (
    <>
      <PageHeading eyebrow="Your Cribby workspace" title={`Good morning, ${firstName}.`} copy="Manage roommate profiles, groups, and available homes from one workspace." action={<Button onClick={() => onNavigate("roommates")} className="h-11 rounded-full px-5 shadow-sm"><UsersRound />Open roommates</Button>} />
      <div className="mt-8 grid gap-4 xl:grid-cols-[minmax(0,1.45fr)_minmax(300px,.75fr)]">
        <Card className="relative min-h-[330px] overflow-hidden border-0 bg-zinc-950 p-0 text-white shadow-[0_28px_70px_rgba(15,23,42,.16)]">
          <Image src="/images/cribby-columbus-apartment.png" alt="Bright two-bedroom apartment living room near campus" fill priority className="object-cover opacity-80" sizes="(max-width: 1280px) 100vw, 760px" />
          <div className="absolute inset-0 bg-[linear-gradient(90deg,rgba(5,12,25,.88),rgba(5,12,25,.28)_65%,rgba(5,12,25,.1))]" />
          <div className="relative flex h-full min-h-[330px] max-w-xl flex-col justify-between p-6 sm:p-8">
            <Badge className="border-white/20 bg-white/14 text-white backdrop-blur-md" variant="outline"><Sparkles className="size-3" />Live marketplace</Badge>
            <div><p className="text-sm font-medium text-blue-100">Browse current published listings</p><h2 className="mt-2 text-3xl font-semibold tracking-[-0.045em] sm:text-4xl">Find a home together.</h2><p className="mt-3 max-w-md text-sm leading-6 text-zinc-200">Use real listing details alongside the shared preferences saved in your roommate group.</p><Button onClick={() => onNavigate("homes")} className="mt-5 h-11 rounded-full bg-white px-5 text-zinc-950 hover:bg-zinc-100">Explore homes</Button></div>
          </div>
        </Card>
        <GroupReadiness />
      </div>
      <SectionHeading title="Browse available homes" copy="Open Homes to view current listings published by Cribby members." action={<Button variant="ghost" onClick={() => onNavigate("homes")}>View homes</Button>} />
      <Card className="mt-5 items-start p-6"><Building2 className="size-6 text-primary" /><h3 className="font-semibold">Live marketplace listings</h3><p className="text-sm text-muted-foreground">Search current homes by location, university, price, availability, room type, and preference.</p><Button variant="outline" onClick={() => onNavigate("homes")}>Browse listings</Button></Card>
    </>
  );
}

function GroupReadiness() {
  return (
    <Card className="gap-5 border-border/70 bg-card/90 p-6 shadow-[0_18px_50px_rgba(15,23,42,.06)]">
      <div className="flex items-start justify-between"><div><p className="text-sm font-medium text-muted-foreground">Roommate groups</p><p className="mt-1 text-2xl font-semibold tracking-[-0.04em]">Plan together</p></div><div className="grid size-11 place-items-center rounded-2xl bg-blue-50 text-primary dark:bg-blue-950/40"><UsersRound className="size-5" /></div></div>
      <p className="text-sm leading-6 text-muted-foreground">Create a private group, invite visible roommate profiles, and maintain shared budget and move-in preferences.</p>
      <p className="text-sm font-medium">Open Roommates to manage your real groups and invitations.</p>
    </Card>
  );
}

function SectionHeading({ title, copy, action }: { title: string; copy: string; action?: React.ReactNode }) {
  return <div className="mt-10 flex items-end justify-between gap-4"><div><h2 className="text-2xl font-semibold tracking-[-0.035em]">{title}</h2><p className="mt-1 text-sm text-muted-foreground">{copy}</p></div>{action}</div>;
}

function RoommatesView({ currentUserId }: { currentUserId: number }) {
  const [section, setSection] = useState<"profiles" | "groups">("profiles");
  return <><div className="mb-6 inline-flex rounded-xl bg-secondary p-1" aria-label="Roommate workspace sections"><Button variant={section === "profiles" ? "default" : "ghost"} onClick={() => setSection("profiles")}>Profiles</Button><Button variant={section === "groups" ? "default" : "ghost"} onClick={() => setSection("groups")}>Groups & invitations</Button></div>{section === "profiles" ? <RoommateProfiles /> : <RoommateGroups currentUserId={currentUserId} />}</>;
}

function SettingsView({ language, theme, t, onLanguageChange, onThemeChange }: { language: LanguageCode; theme: ThemeMode; t: (key: TranslationKey) => string; onLanguageChange: (language: LanguageCode) => void; onThemeChange: (theme: ThemeMode) => void }) {
  const themes = [
    { value: "system" as const, label: t("system"), icon: Monitor },
    { value: "light" as const, label: t("light"), icon: Sun },
    { value: "dark" as const, label: t("dark"), icon: Moon },
  ];

  return (
    <>
      <PageHeading eyebrow={t("settingsEyebrow")} title={t("settingsTitle")} copy={t("settingsCopy")} />
      <div className="mt-8 grid gap-5 xl:grid-cols-[minmax(0,1.1fr)_minmax(300px,.9fr)]">
        <div className="space-y-5">
          <Card className="gap-6 border-border/70 p-6 sm:p-8">
            <div className="flex items-start gap-3">
              <span className="grid size-11 shrink-0 place-items-center rounded-2xl bg-secondary text-primary"><Palette className="size-5" /></span>
              <div><h2 className="font-semibold">{t("appearance")}</h2><p className="mt-1 text-sm leading-6 text-muted-foreground">{t("appearanceCopy")}</p></div>
            </div>
            <fieldset>
              <legend className="text-sm font-medium">{t("theme")}</legend>
              <div className="mt-3 grid grid-cols-3 gap-2 sm:gap-3">
                {themes.map(({ value, label, icon: Icon }) => (
                  <button key={value} type="button" aria-pressed={theme === value} onClick={() => onThemeChange(value)} className={`relative flex min-h-24 flex-col items-center justify-center gap-2 rounded-2xl border px-2 text-sm font-medium transition active:scale-[.98] ${theme === value ? "border-primary bg-primary text-primary-foreground shadow-sm" : "border-border bg-card hover:bg-secondary"}`}>
                    <Icon className="size-5" />
                    <span>{label}</span>
                    {theme === value && <span className="sr-only">{t("activeChoice")}</span>}
                  </button>
                ))}
              </div>
            </fieldset>
          </Card>

          <Card className="gap-5 border-border/70 p-6 sm:p-8">
            <div className="flex items-start gap-3">
              <span className="grid size-11 shrink-0 place-items-center rounded-2xl bg-secondary text-primary"><Globe2 className="size-5" /></span>
              <div><h2 className="font-semibold">{t("language")}</h2><p className="mt-1 text-sm leading-6 text-muted-foreground">{t("languageCopy")}</p></div>
            </div>
            <div>
              <Label htmlFor="app-language">{t("language")}</Label>
              <select id="app-language" value={language} onChange={(event) => isLanguageCode(event.target.value) && onLanguageChange(event.target.value)} className="mt-2 h-12 w-full rounded-xl border border-input bg-background px-3 text-sm outline-none focus-visible:ring-2 focus-visible:ring-ring">
                {languages.map((item) => <option key={item.code} value={item.code}>{item.nativeName} — {item.name}</option>)}
              </select>
              <p className="mt-3 flex items-start gap-2 text-xs leading-5 text-muted-foreground"><ShieldCheck className="mt-0.5 size-3.5 shrink-0 text-primary" />{t("preferenceStorage")}</p>
            </div>
          </Card>
        </div>

        <Card className="relative min-h-[340px] overflow-hidden border-border/70 bg-[radial-gradient(circle_at_85%_10%,color-mix(in_srgb,var(--primary)_18%,transparent),transparent_42%),var(--card)] p-7 shadow-[0_20px_60px_rgba(15,23,42,.08)] sm:p-9">
          <Badge variant="outline" className="w-fit bg-background/70 backdrop-blur">{t("preview")}</Badge>
          <div className="mt-auto max-w-md">
            <div className="mb-6 flex items-center gap-3"><span className="grid size-11 place-items-center rounded-2xl bg-primary text-primary-foreground"><Home className="size-5" /></span><span className="text-lg font-semibold tracking-[-.03em]">Cribby</span></div>
            <h2 className="text-3xl font-semibold tracking-[-.045em] sm:text-4xl">{t("previewTitle")}</h2>
            <p className="mt-3 text-sm leading-6 text-muted-foreground">{t("previewCopy")}</p>
          </div>
        </Card>
      </div>
    </>
  );
}

function ProfileView({ user, onUserUpdated, onSignedOut }: { user: CribbyUser; onUserUpdated: (user: CribbyUser) => void; onSignedOut: () => void }) {
  const [editing, setEditing] = useState(false);
  const [profile, setProfile] = useState(user);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const requestId = useRef(0);

  const loadProfile = useCallback(async () => {
    const currentRequest = ++requestId.current;
    setLoading(true);
    setLoadError("");
    try {
      const loaded = await getMyProfile();
      if (requestId.current !== currentRequest) return;
      setProfile(loaded);
      onUserUpdated(loaded);
    } catch (caught) {
      if (requestId.current !== currentRequest) return;
      setLoadError(caught instanceof Error ? caught.message : "Unable to load your profile.");
    } finally {
      if (requestId.current === currentRequest) setLoading(false);
    }
  }, [onUserUpdated]);

  useEffect(() => {
    queueMicrotask(() => void loadProfile());
    return () => { requestId.current += 1; };
  }, [loadProfile]);

  function acceptUpdate(updated: CribbyUser) {
    requestId.current += 1;
    setProfile(updated);
    onUserUpdated(updated);
    setEditing(false);
  }

  const initials = `${profile.firstName[0] ?? ""}${profile.lastName[0] ?? ""}`.toUpperCase();
  const badges = profile.verificationBadges.map((badge) => badge.replaceAll("_", " ").toLowerCase());
  return (
    <><PageHeading eyebrow="Account profile" title="Your profile." copy={profile.userType === "LANDLORD" ? "Keep your contact details current for your property account." : "Keep your contact details and roommate introduction current."} action={<Button disabled={loading || Boolean(loadError)} onClick={() => setEditing(!editing)} className="h-11 rounded-full" variant={editing ? "secondary" : "default"}>{editing ? <><X />Cancel editing</> : "Edit profile"}</Button>} /><div className="mt-8 grid gap-5 xl:grid-cols-[minmax(0,1.2fr)_minmax(300px,.8fr)]"><Card className="gap-6 border-border/70 p-6 sm:p-8"><div className="flex items-center gap-4"><Avatar className="size-20"><AvatarFallback className="bg-primary text-xl font-semibold text-primary-foreground">{initials}</AvatarFallback></Avatar><div><h2 className="text-xl font-semibold">{profile.firstName} {profile.lastName}</h2><p className="text-sm text-muted-foreground">{profile.email}</p><p className="mt-2 text-xs text-muted-foreground">{badges.length ? `Verified: ${badges.join(", ")}` : "No identity verification badges"}</p></div></div>{loading && <p role="status" className="flex items-center gap-2 border-t border-border pt-6 text-sm text-muted-foreground"><LoaderCircle className="size-4 animate-spin" />Refreshing profile…</p>}{loadError && <div role="alert" className="border-t border-border pt-6"><p className="text-sm text-destructive">{loadError}</p><Button type="button" variant="outline" className="mt-3 rounded-full" onClick={() => void loadProfile()}>Try again</Button></div>}{!loading && !loadError && (editing ? <ProfileForm user={profile} onSaved={acceptUpdate} /> : <div className="grid gap-5 border-t border-border pt-6 sm:grid-cols-2">{[["University", profile.universityName || "Not provided"], ["Phone", profile.phoneNumber || "Not provided"], ["Gender", profile.gender || "Not provided"], ["Account type (self-described)", profile.userType.replaceAll("_", " ").toLowerCase()], ["About you", profile.bio || "Not provided"]].map(([label, value]) => <div key={label} className={label === "About you" ? "sm:col-span-2" : ""}><p className="text-xs font-semibold uppercase tracking-[0.08em] text-muted-foreground">{label}</p><p className="mt-1 whitespace-pre-wrap text-sm font-medium capitalize">{value}</p></div>)}</div>)}</Card><Card className="h-fit gap-4 border-border/70 p-6"><h2 className="font-semibold">Security</h2><p className="text-sm leading-6 text-muted-foreground">Use a unique password and review account access regularly.</p><PasswordDialog onPasswordChanged={onSignedOut} /></Card></div></>
  );
}

type ProfileFormValues = Required<Pick<UpdateProfilePayload, "firstName" | "lastName">> & Record<"phoneNumber" | "universityName" | "bio" | "gender", string>;
type ProfileFieldErrors = Partial<Record<keyof ProfileFormValues, string>>;

function validateProfile(values: ProfileFormValues): ProfileFieldErrors {
  const errors: ProfileFieldErrors = {};
  const firstName = values.firstName.trim();
  const lastName = values.lastName.trim();
  if (firstName.length < 2 || firstName.length > 100) errors.firstName = "First name must be between 2 and 100 characters.";
  if (lastName.length < 2 || lastName.length > 100) errors.lastName = "Last name must be between 2 and 100 characters.";
  if (values.phoneNumber && !/^[+0-9 .()-]{7,30}$/.test(values.phoneNumber)) errors.phoneNumber = "Enter a valid phone number using 7 to 30 supported characters.";
  if (values.universityName.length > 160) errors.universityName = "University name must be 160 characters or fewer.";
  if (values.bio.length > 1000) errors.bio = "About you must be 1000 characters or fewer.";
  if (values.gender.length > 40) errors.gender = "Gender must be 40 characters or fewer.";
  return errors;
}

function ProfileForm({ user, onSaved }: { user: CribbyUser; onSaved: (user: CribbyUser) => void }) {
  const [values, setValues] = useState<ProfileFormValues>({ firstName: user.firstName, lastName: user.lastName, phoneNumber: user.phoneNumber ?? "", universityName: user.universityName ?? "", bio: user.bio ?? "", gender: user.gender ?? "" });
  const [errors, setErrors] = useState<ProfileFieldErrors>({});
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  function change(field: keyof ProfileFormValues, value: string) {
    setValues((current) => ({ ...current, [field]: value }));
    setErrors((current) => ({ ...current, [field]: undefined }));
  }

  async function save(event: FormEvent) {
    event.preventDefault();
    if (saving) return;
    const validationErrors = validateProfile(values);
    setErrors(validationErrors);
    setError("");
    if (Object.keys(validationErrors).length) return;
    setSaving(true);
    const payload: UpdateProfilePayload = { firstName: values.firstName.trim(), lastName: values.lastName.trim(), phoneNumber: values.phoneNumber.trim(), universityName: values.universityName, bio: values.bio, gender: values.gender };
    try {
      const updated = await updateMyProfile(payload);
      onSaved(updated);
      toast.success("Profile updated");
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Unable to update your profile.");
    } finally {
      setSaving(false);
    }
  }

  const field = (name: keyof ProfileFormValues, label: string, options?: { required?: boolean; maxLength?: number; className?: string }) => <div className={options?.className}><Label htmlFor={`profile-${name}`}>{label}{options?.required ? " *" : " (optional)"}</Label><Input id={`profile-${name}`} value={values[name]} required={options?.required} maxLength={options?.maxLength} aria-invalid={Boolean(errors[name])} aria-describedby={errors[name] ? `profile-${name}-error` : undefined} onChange={(event) => change(name, event.target.value)} className="mt-2 h-11" />{errors[name] && <p id={`profile-${name}-error`} className="mt-1 text-xs text-destructive">{errors[name]}</p>}</div>;
  return <form onSubmit={save} className="grid gap-4 border-t border-border pt-6 sm:grid-cols-2">{field("firstName", "First name", { required: true, maxLength: 100 })}{field("lastName", "Last name", { required: true, maxLength: 100 })}{field("phoneNumber", "Phone number", { maxLength: 30 })}{field("universityName", "University name", { maxLength: 160 })}{field("gender", "Gender", { maxLength: 40, className: "sm:col-span-2" })}<div className="sm:col-span-2"><Label htmlFor="profile-bio">About you (optional)</Label><Textarea id="profile-bio" value={values.bio} maxLength={1000} aria-invalid={Boolean(errors.bio)} aria-describedby={errors.bio ? "profile-bio-error" : undefined} onChange={(event) => change("bio", event.target.value)} placeholder="Tell potential roommates a little about yourself." className="mt-2 min-h-28" />{errors.bio && <p id="profile-bio-error" className="mt-1 text-xs text-destructive">{errors.bio}</p>}</div>{error && <p role="alert" className="sm:col-span-2 text-sm text-destructive">{error}</p>}<p className="sm:col-span-2 text-xs text-muted-foreground">Required fields are marked with *. Leave the optional phone number empty to remove it.</p><div className="sm:col-span-2 flex justify-end"><Button disabled={saving} className="h-11 rounded-full px-6">{saving ? <><LoaderCircle className="animate-spin" />Saving…</> : "Save changes"}</Button></div></form>;
}

function PasswordDialog({ onPasswordChanged }: { onPasswordChanged: () => void }) {
  const [open, setOpen] = useState(false);
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  async function update(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError("");
    const data = new FormData(event.currentTarget);
    try {
      await changePassword(String(data.get("currentPassword")), String(data.get("newPassword")));
      await logout();
      toast.success("Password updated. Sign in again with your new password.");
      setOpen(false);
      onPasswordChanged();
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Unable to update the password.");
    } finally {
      setSubmitting(false);
    }
  }
  return <Dialog open={open} onOpenChange={setOpen}><DialogTrigger asChild><Button variant="outline" className="h-11 justify-start rounded-xl"><KeyRound />Update password</Button></DialogTrigger><DialogContent className="rounded-2xl"><form onSubmit={update}><DialogHeader><DialogTitle>Update password</DialogTitle><DialogDescription>Use at least 12 characters that you do not reuse elsewhere. All refresh sessions will be revoked.</DialogDescription></DialogHeader><div className="space-y-4 py-5"><div><Label htmlFor="current-password">Current password</Label><Input id="current-password" name="currentPassword" type="password" autoComplete="current-password" minLength={8} required className="mt-2 h-11" /></div><div><Label htmlFor="new-password">New password</Label><Input id="new-password" name="newPassword" type="password" autoComplete="new-password" minLength={12} required className="mt-2 h-11" /></div><AuthError message={error} /></div><DialogFooter><Button variant="outline" type="button" onClick={() => setOpen(false)}>Cancel</Button><Button disabled={submitting} type="submit">{submitting ? <><LoaderCircle className="animate-spin" />Updating…</> : "Update password"}</Button></DialogFooter></form></DialogContent></Dialog>;
}
