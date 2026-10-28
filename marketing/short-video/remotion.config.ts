import {Config} from "@remotion/cli/config";

// Stills and video frames are PNG. With JPEG frames the mp4 gets a full-range color format (yuvj420p),
// which some apps do not like. PNG frames give the normal yuv420p.
Config.setVideoImageFormat("png");
Config.setStillImageFormat("png");
// Replace old files when we render again.
Config.setOverwriteOutput(true);
