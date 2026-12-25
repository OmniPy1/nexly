import { makeId } from "@/lib/nexly/format";
import { safeName } from "@/lib/nexly/names";
import type { DownloadFormat, DownloadJob, DownloadScale } from "@/lib/nexly/types";
import { useNexly } from "@/lib/nexly/store";

export { safeName } from "@/lib/nexly/names";

function loadImage(src: string) {
  return new Promise<HTMLImageElement>((resolve, reject) => {
    const image = new Image();
    image.onload = () => resolve(image);
    image.onerror = () => reject(new Error("Could not read the image"));
    image.src = src;
  });
}

export async function buildImageBlob(job: Pick<DownloadJob, "src" | "title" | "kicker" | "scale" | "format" | "quality">) {
  const image = job.src ? await loadImage(job.src) : null;
  const width = (image?.naturalWidth || 1080) * job.scale;
  const height = (image?.naturalHeight || 1350) * job.scale;
  const canvas = document.createElement("canvas");
  canvas.width = width;
  canvas.height = height;
  const context = canvas.getContext("2d");
  if (!context) throw new Error("Canvas is unavailable");
  context.imageSmoothingEnabled = true;
  context.imageSmoothingQuality = "high";
  if (image) {
    context.drawImage(image, 0, 0, width, height);
  } else {
    context.fillStyle = "#121214";
    context.fillRect(0, 0, width, height);
    context.fillStyle = "#f2f2f3";
    context.font = `${Math.round(42 * job.scale)}px sans-serif`;
    context.fillText(job.title, 48, 140);
    context.font = `${Math.round(18 * job.scale)}px sans-serif`;
    context.fillText(job.kicker, 48, 190);
  }
  const mime = job.format === "jpeg" ? "image/jpeg" : job.format === "webp" ? "image/webp" : "image/png";
  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, mime, job.quality));
  if (!blob) throw new Error("Could not encode the image");
  return blob;
}

export function saveBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1500);
}

async function saveRemote(src: string, filename: string) {
  const response = await fetch(src);
  if (!response.ok) throw new Error("Could not read the file");
  const blob = await response.blob();
  saveBlob(blob, filename);
  return blob.size;
}

export function resumeDownloads() {
  if (!running) void drain();
}

let running = false;

async function drain() {
  running = true;
  try {
    while (true) {
      const job = useNexly.getState().downloads.find((item) => item.status === "queued");
      if (!job) break;
      useNexly.getState().patchDownload(job.id, { status: "preparing", error: undefined });
      try {
        if (job.kind === "video") {
          if (!job.src) throw new Error("This video has no file");
          const bytes = await saveRemote(job.src, job.filename);
          useNexly.getState().patchDownload(job.id, { status: "done", bytes });
        } else {
          const blob = await buildImageBlob(job);
          saveBlob(blob, job.filename);
          useNexly.getState().patchDownload(job.id, { status: "done", bytes: blob.size });
        }
      } catch (error) {
        useNexly.getState().patchDownload(job.id, {
          status: "failed",
          error: error instanceof Error ? error.message : "Failed",
        });
      }
    }
  } finally {
    running = false;
  }
}

export function queueDownload(input: Omit<DownloadJob, "id" | "status" | "createdAt" | "error" | "bytes">) {
  const job: DownloadJob = {
    ...input,
    id: makeId("dl"),
    status: "queued",
    createdAt: Date.now(),
  };
  useNexly.getState().addDownload(job);
  if (!running) void drain();
  return job.id;
}

export const SCALE_OPTIONS: DownloadScale[] = [1, 2, 3];
export const FORMAT_OPTIONS: DownloadFormat[] = ["png", "jpeg", "webp"];
