import { useEffect, useRef } from 'react';
import { defineDatasetEditor } from '@armature/elements';
import { syncController } from '../../board/sync-controller';

/** An organization's datasets (INC-14b), in the element every host shares. */
export function TabDatasets() {
  const place = useRef<HTMLDivElement>(null);

  useEffect(() => {
    let live = true;
    void defineDatasetEditor().then((tag) => {
      if (!live) return;
      const editor = Object.assign(document.createElement(tag), {
        datasets: syncController.datasets(),
        endpoints: syncController.endpoints(),
      });
      place.current?.replaceChildren(editor);
    });
    return () => {
      live = false;
    };
  }, []);

  return <div ref={place} />;
}
