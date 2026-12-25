import { useRef, useState } from "react";
import { DownloadOptions } from "@/components/nexly/downloads";
import { MediaFrame } from "@/components/nexly/media-frame";
import { useNexly } from "@/lib/nexly/store";

export function MediaViewer({ postId, index }: { postId: string; index: number }) {
  const post = useNexly((state) => state.posts.find((item) => item.id === postId) ?? null);
  const media = post?.media?.[index];
  const [scale, setScale] = useState(1);
  const [origin, setOrigin] = useState({ x: 0, y: 0 });
  const drag = useRef<{ x: number; y: number; ox: number; oy: number } | null>(null);

  if (!media) return <p className="px-5 py-10 text-sm text-muted">This frame is gone.</p>;

  return (
    <div className="px-4 py-4">
      <div
        className="overflow-hidden rounded-card border border-line"
        onPointerDown={(event) => {
          drag.current = { x: event.clientX, y: event.clientY, ox: origin.x, oy: origin.y };
          event.currentTarget.setPointerCapture(event.pointerId);
        }}
        onPointerMove={(event) => {
          if (!drag.current) return;
          setOrigin({
            x: drag.current.ox + event.clientX - drag.current.x,
            y: drag.current.oy + event.clientY - drag.current.y,
          });
        }}
        onPointerUp={() => {
          drag.current = null;
        }}
      >
        <div style={{ transform: `translate(${origin.x}px, ${origin.y}px) scale(${scale})` }}>
          <MediaFrame media={media} className="min-h-72 rounded-none border-0" />
        </div>
      </div>
      <DownloadOptions title={media.title} kicker={media.kicker} src={media.src} kind={media.kind ?? "image"} />
      <div className="mt-4 flex gap-2">
        <button type="button" className="min-h-11 flex-1 rounded-xl border border-line" onClick={() => setScale((value) => Math.max(1, value - 0.25))}>
          Smaller
        </button>
        <button type="button" className="min-h-11 flex-1 rounded-xl border border-line" onClick={() => setScale((value) => Math.min(3, value + 0.25))}>
          Larger
        </button>
        <button
          type="button"
          className="min-h-11 flex-1 rounded-xl border border-line"
          onClick={() => {
            setScale(1);
            setOrigin({ x: 0, y: 0 });
          }}
        >
          Reset
        </button>
      </div>
    </div>
  );
}
