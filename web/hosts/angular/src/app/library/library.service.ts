import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import type { GadgetTypeResource } from '@armature/core';
import { environment } from '../../environments/environment';
import { SyncController } from '../board/sync-controller.service';
import { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';

/** A contributed gadget type as the library shows it: the server's entry without its resource fields. */
export function libraryEntryOf(type: GadgetTypeResource): IGadget {
  const { id: _id, href: _href, '@type': _type, ...entry } = type;
  return { tags: [], actions: [], propertyPages: [], subtitle: '', description: '', icon: 'widgets', instanceId: 0, ...entry } as IGadget;
}

/** The key a library entry is known by: a contributed type's own name, else its componentType. */
export function libraryKeyOf(gadget: IGadget): string {
  return gadget.type ?? gadget.componentType;
}

@Injectable({ providedIn: 'root' })
export class LibraryService {
  env: any;

  constructor(private _http: HttpClient, private syncController: SyncController) {
    this.env = environment;
  }

  getLibrary() {
    let libraryJson = '';

    if (this.env.production == true) {
      libraryJson = 'library-prod.json';
    } else {
      libraryJson = 'library.json';
    }
    return this._http.get<IGadget[]>('/assets/api/' + libraryJson);
  }

  /**
   * The gadget types capabilities contribute now (INC-06d), when signed in to a backend; none otherwise,
   * or when the backend cannot say.
   */
  async contributedTypes(): Promise<IGadget[]> {
    if (!this.syncController.sync.signedIn) return [];
    try {
      return (await this.syncController.sync.capabilities().contributedTypes()).map(libraryEntryOf);
    } catch {
      return [];
    }
  }
}
