import { useLayoutEffect, useRef } from 'react';
import gsap from 'gsap';
import { Flip } from 'gsap/Flip';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { SplitText } from 'gsap/SplitText';

if (typeof window !== 'undefined') gsap.registerPlugin(Flip, ScrollTrigger, SplitText);

/** Someone who asked their system for less motion sees every graphic finished, and still. */
export const wantsMotion = () => window.matchMedia('(prefers-reduced-motion: no-preference)').matches;

/**
 * Runs `build` for the element the returned ref is on, and undoes everything it did when the page goes away.
 * The markup is always the finished picture, so it reads the same without scripts and with less motion; `build`
 * sets the starting state itself.
 */
export function useMotion(build) {
  const ref = useRef(null);
  useLayoutEffect(() => {
    const context = gsap.context(() => {}, ref);
    if (wantsMotion()) context.add(() => build(ref.current, gsap.utils.selector(ref)));
    return () => context.revert();
  }, []);
  return ref;
}

export { Flip, gsap, ScrollTrigger, SplitText };
