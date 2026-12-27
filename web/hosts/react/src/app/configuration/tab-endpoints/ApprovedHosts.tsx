import { useEffect, useRef } from 'react';
import { defineApprovedHosts } from '@armature/elements';
import { syncController } from '../../board/sync-controller';

/** The hosts an organization's endpoints may be on (INC-14c), in the element every host shares. */
export function ApprovedHosts({ address, onChange }: { address: string; onChange: () => void }) {
  const place = useRef<HTMLDivElement>(null);
  const element = useRef<HTMLElement | null>(null);
  const latest = useRef({ address, onChange });

  useEffect(() => {
    latest.current = { address, onChange };
    if (element.current) Object.assign(element.current, { address });
  }, [address, onChange]);

  useEffect(() => {
    let live = true;
    void defineApprovedHosts().then((tag) => {
      if (!live) return;
      element.current = Object.assign(document.createElement(tag), {
        client: syncController.endpoints(),
        address: latest.current.address,
      });
      element.current.addEventListener('armature-hosts-change', () => latest.current.onChange());
      place.current?.replaceChildren(element.current);
    });
    return () => {
      live = false;
      element.current = null;
    };
  }, []);

  return <div ref={place} />;
}
