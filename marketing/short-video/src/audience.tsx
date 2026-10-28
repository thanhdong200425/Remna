import React, {createContext, useContext} from "react";
import {COPY, type Audience, type VideoCopy} from "./copy";

const CopyContext = createContext<VideoCopy | null>(null);

// Gives every scene and component inside it the text of one audience.
export const CopyProvider: React.FC<{audience: Audience; children: React.ReactNode}> = ({audience, children}) => (
  <CopyContext.Provider value={COPY[audience]}>{children}</CopyContext.Provider>
);

// There is no default audience. A component outside a CopyProvider fails here,
// so a video can never show the text of the wrong audience.
export const useCopy = (): VideoCopy => {
  const copy = useContext(CopyContext);
  if (copy === null) {
    throw new Error("useCopy() needs a <CopyProvider> above it.");
  }
  return copy;
};
