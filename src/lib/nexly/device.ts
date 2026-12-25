import type { FluidityPrefs, FrameRate, Smoothness } from "@/lib/nexly/types";

export type DeviceReport = {
  model: string;
  panelHz: number;
  cores: number;
  memoryMb: number;
};

function nearestRate(hz: number): FrameRate {
  if (hz >= 110) return 120;
  if (hz >= 80) return 90;
  if (hz >= 45) return 60;
  return 30;
}

function smoothnessFor(report: DeviceReport): Smoothness {
  if (report.panelHz >= 90 && report.cores >= 6 && report.memoryMb >= 4000) return "fluid";
  if (report.cores <= 4 || report.memoryMb > 0 && report.memoryMb < 3000) return "calm";
  return "balanced";
}

export function recommend(report: DeviceReport): FluidityPrefs {
  return {
    fps: nearestRate(report.panelHz),
    smoothness: smoothnessFor(report),
    matchPhone: true,
    model: report.model,
    panelHz: report.panelHz,
  };
}

export function readDevice(): DeviceReport {
  const native = (window as Window & { NexlyAndroid?: { device?: () => string } }).NexlyAndroid;
  if (native?.device) {
    try {
      const parsed = JSON.parse(native.device()) as Partial<DeviceReport>;
      return {
        model: parsed.model || "This phone",
        panelHz: Number(parsed.panelHz) || 60,
        cores: Number(parsed.cores) || navigator.hardwareConcurrency || 4,
        memoryMb: Number(parsed.memoryMb) || 0,
      };
    } catch {
      // fall through to the browser estimate
    }
  }
  const memory = (navigator as Navigator & { deviceMemory?: number }).deviceMemory;
  return {
    model: /Android/i.test(navigator.userAgent) ? "This phone" : "This browser",
    panelHz: 60,
    cores: navigator.hardwareConcurrency || 4,
    memoryMb: memory ? memory * 1024 : 0,
  };
}
