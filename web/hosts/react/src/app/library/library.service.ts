import { from, type Observable } from 'rxjs';
import type { GadgetTypeResource } from '@armature/core';
import { environment } from 'src/environments/environment';
import { syncController } from '../board/sync-controller';
import type { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';

/** A contributed gadget type as the library shows it: the server's entry without its resource fields. */
export function libraryEntryOf(type: GadgetTypeResource): IGadget {
  const { id: _id, href: _href, '@type': _type, ...entry } = type;
  return { tags: [], actions: [], propertyPages: [], subtitle: '', description: '', icon: 'widgets', instanceId: 0, ...entry } as IGadget;
}

/** The key a library entry is known by: a contributed type's own name, else its componentType. */
export function libraryKeyOf(gadget: IGadget): string {
  return gadget.type ?? gadget.componentType;
}

class LibraryServiceImpl {
  getLibrary(): Observable<IGadget[]> {
    const libraryJson = environment.production ? 'library-prod.json' : 'library.json';
    return from(fetch(`/assets/api/${libraryJson}`).then((res) => res.json() as Promise<IGadget[]>));
  }

  /**
   * The gadget types capabilities contribute now (INC-06d), when signed in to a backend; none otherwise,
   * or when the backend cannot say.
   */
  async contributedTypes(): Promise<IGadget[]> {
    if (!syncController.signedIn) return [];
    try {
      return (await syncController.capabilities().contributedTypes()).map(libraryEntryOf);
    } catch {
      return [];
    }
  }
}

export const libraryService = new LibraryServiceImpl();
