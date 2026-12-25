export type AccentId = "violet" | "ice" | "amber" | "ink";
export type Appearance = "system" | "dark" | "light";

export type Account = {
  id: string;
  handle: string;
  name: string;
  bio: string;
  location: string;
  joined: string;
  followers: number;
  followingIds: string[];
  portrait?: string;
};

export type MediaTone = "ink" | "paper" | "line" | "dusk";

export type Media = {
  id: string;
  tone: MediaTone;
  kicker: string;
  title: string;
  src?: string;
  kind?: "image" | "video";
};

export type DownloadScale = 1 | 2 | 3;
export type DownloadFormat = "png" | "jpeg" | "webp";
export type DownloadStatus = "queued" | "preparing" | "done" | "failed";

export type DownloadJob = {
  id: string;
  title: string;
  kicker: string;
  src?: string;
  kind: "image" | "video";
  scale: DownloadScale;
  format: DownloadFormat;
  quality: number;
  filename: string;
  status: DownloadStatus;
  error?: string;
  createdAt: number;
  bytes?: number;
};

export type Post = {
  id: string;
  authorId: string;
  text: string;
  createdAt: number;
  replyToId?: string;
  quoteId?: string;
  media?: Media[];
  likeIds: string[];
  repostIds: string[];
  bookmarkIds: string[];
  removed?: boolean;
};

export type NList = {
  id: string;
  ownerId: string;
  name: string;
  description: string;
  memberIds: string[];
};

export type NoticeKind = "like" | "repost" | "reply" | "follow";

export type Notice = {
  id: string;
  accountId: string;
  kind: NoticeKind;
  actorId: string;
  postId?: string;
  createdAt: number;
  read: boolean;
};

export type NavKey = "home" | "search" | "alerts" | "bookmarks" | "lists";

export type NavPrefs = {
  order: NavKey[];
  hidden: NavKey[];
  side: "bottom" | "left" | "right";
  offset: number;
  size: number;
  opacity: number;
  blur: number;
  showLabels: boolean;
  radius: number;
  material: "solid" | "glass";
};

export type ThemePrefs = {
  appearance: Appearance;
  accent: AccentId;
  amoled: boolean;
  reducedMotion: boolean;
  radius: number;
  typeScale: "sm" | "md" | "lg";
  density: "compact" | "regular" | "roomy";
  mediaFirst: boolean;
  captions: boolean;
  iconStyle: "outline" | "filled";
  font: "manrope" | "system";
};

export type FrameRate = 30 | 60 | 90 | 120;
export type Smoothness = "calm" | "balanced" | "fluid";

export type FluidityPrefs = {
  fps: FrameRate;
  smoothness: Smoothness;
  matchPhone: boolean;
  model: string;
  panelHz: number;
};

export type LabsPrefs = {
  stories: boolean;
  swipeBookmark: boolean;
  swipeMute: boolean;
  swipeThreshold: number;
  dataSaver: boolean;
  experimentalAssist: boolean;
  showForYou: boolean;
};

export type PrivacyPrefs = {
  confirmPost: boolean;
  hideOnLeave: boolean;
};

export type SmartPrefs = {
  hideReposts: boolean;
  mediaOnly: boolean;
  muteWords: string[];
};

export type Scope = {
  mutedIds: string[];
  blockedIds: string[];
  pinnedPostId: string | null;
};

export const emptyScope: Scope = { mutedIds: [], blockedIds: [], pinnedPostId: null };

export type ExperienceProfile = {
  id: string;
  name: string;
  theme: ThemePrefs;
  nav: NavPrefs;
  labs?: LabsPrefs;
};

export type Screen =
  | { name: "welcome" }
  | { name: "home" }
  | { name: "foryou" }
  | { name: "search" }
  | { name: "notifications" }
  | { name: "bookmarks" }
  | { name: "lists" }
  | { name: "list"; id: string }
  | { name: "profile"; handle: string }
  | { name: "thread"; id: string }
  | { name: "compose"; replyToId?: string; quoteId?: string }
  | { name: "media"; postId: string; index: number }
  | { name: "settings" }
  | { name: "theme" }
  | { name: "navstudio" }
  | { name: "playground" }
  | { name: "smart" }
  | { name: "ai" }
  | { name: "medialab" }
  | { name: "mod" }
  | { name: "privacy" }
  | { name: "diagnostics" }
  | { name: "accounts" }
  | { name: "communities" }
  | { name: "messages" }
  | { name: "labs" }
  | { name: "feedstudio" }
  | { name: "gestures" }
  | { name: "performance" }
  | { name: "store" }
  | { name: "downloads" };
