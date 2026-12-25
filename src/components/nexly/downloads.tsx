import { useState } from "react";
import { toast } from "sonner";
import { FORMAT_OPTIONS, SCALE_OPTIONS, queueDownload, resumeDownloads, safeName } from "@/lib/nexly/downloads";
import { useNexly } from "@/lib/nexly/store";
import type { DownloadFormat, DownloadScale } from "@/lib/nexly/types";
import { cn } from "@/lib/cn";

export function DownloadOptions({
  title,
  kicker,
  src,
  kind = "image",
}: {
  title: string;
  kicker: string;
  src?: string;
  kind?: "image" | "video";
}) {
  const [scale, setScale] = useState<DownloadScale>(1);
  const [format, setFormat] = useState<DownloadFormat>("png");
  const [quality, setQuality] = useState(0.92);
  const [name, setName] = useState(safeName(title, kind === "video" ? "mp4" : "png"));
  const video = kind === "video";

  return (
    <div className="mt-4 rounded-card border border-line p-3">
      <p className="text-sm text-muted">
        {video
          ? "Video saves the file this client already has. Upscale is for images."
          : "Upscale redraws the image this client already has, then saves it."}
      </p>
      {video ? null : (
        <>
          <p className="mt-4 text-xs font-medium tracking-wide text-muted uppercase">Scale</p>
          <div className="mt-2 flex gap-2">
            {SCALE_OPTIONS.map((value) => (
              <button
                key={value}
                type="button"
                onClick={() => setScale(value)}
                className={cn("min-h-11 flex-1 rounded-xl border border-line text-sm", scale === value && "bg-fg text-bg")}
              >
                {value}x
              </button>
            ))}
          </div>
          <p className="mt-4 text-xs font-medium tracking-wide text-muted uppercase">Format</p>
          <div className="mt-2 flex gap-2">
            {FORMAT_OPTIONS.map((value) => (
              <button
                key={value}
                type="button"
                onClick={() => {
                  setFormat(value);
                  setName(safeName(name.replace(/\.[a-z0-9]+$/, ""), value === "jpeg" ? "jpg" : value));
                }}
                className={cn("min-h-11 flex-1 rounded-xl border border-line text-sm", format === value && "bg-fg text-bg")}
              >
                {value}
              </button>
            ))}
          </div>
          {format === "png" ? null : (
            <label className="mt-4 block">
              <span className="flex justify-between text-sm">
                <span>Quality</span>
                <span className="nx-num text-muted">{Math.round(quality * 100)}</span>
              </span>
              <input type="range" min={0.6} max={1} step={0.02} value={quality} onChange={(event) => setQuality(Number(event.target.value))} className="mt-2" />
            </label>
          )}
        </>
      )}
      <label className="mt-4 block text-sm">
        File name
        <input value={name} onChange={(event) => setName(event.target.value)} className="mt-2 min-h-11 w-full rounded-xl border border-line bg-surface px-3" />
      </label>
      <button
        type="button"
        className="mt-4 min-h-11 w-full rounded-xl bg-fg text-sm font-medium text-bg"
        onClick={() => {
          queueDownload({
            title,
            kicker,
            src,
            kind,
            scale: video ? 1 : scale,
            format: video ? "png" : format,
            quality,
            filename: name.includes(".") ? name : safeName(name, video ? "mp4" : format === "jpeg" ? "jpg" : format),
          });
          toast("Queued", { description: "It will save through this browser." });
        }}
      >
        Download
      </button>
    </div>
  );
}

export function DownloadsView() {
  const downloads = useNexly((state) => state.downloads);
  const retryDownload = useNexly((state) => state.retryDownload);
  const removeDownload = useNexly((state) => state.removeDownload);
  const clearDownloads = useNexly((state) => state.clearDownloads);
  return (
    <div className="px-4 py-4">
      <p className="text-sm text-muted">Files this client already holds. Protected or DRM media is not fetched.</p>
      {downloads.length === 0 ? <p className="mt-4 text-sm text-subtle">Nothing queued.</p> : null}
      <ul>
        {downloads.map((job) => (
          <li key={job.id} className="border-b border-line py-3">
            <span className="flex items-baseline justify-between gap-3">
              <span className="font-medium">{job.title}</span>
              <span className="text-xs text-muted">{job.status}</span>
            </span>
            <p className="mt-1 text-sm text-muted">
              {job.kind === "video" ? "Video" : `${job.scale}x ${job.format}`} · {job.filename}
              {job.bytes ? ` · ${job.bytes} bytes` : ""}
            </p>
            {job.error ? <p className="mt-1 text-sm text-danger">{job.error}</p> : null}
            <div className="mt-2 flex gap-2">
              {job.status === "failed" ? (
                <button
                  type="button"
                  className="min-h-11 px-2 text-sm"
                  onClick={() => {
                    retryDownload(job.id);
                    resumeDownloads();
                  }}
                >
                  Retry
                </button>
              ) : null}
              <button type="button" className="min-h-11 px-2 text-sm text-muted" onClick={() => removeDownload(job.id)}>
                Remove
              </button>
            </div>
          </li>
        ))}
      </ul>
      {downloads.length > 0 ? (
        <button type="button" className="mt-4 min-h-11 text-sm text-muted" onClick={clearDownloads}>
          Clear finished
        </button>
      ) : null}
    </div>
  );
}
