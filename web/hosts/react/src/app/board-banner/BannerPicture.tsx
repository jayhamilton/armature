import { useState } from 'react';
import Button from '@mui/material/Button';
import IconButton from '@mui/material/IconButton';
import Popover from '@mui/material/Popover';
import Tooltip from '@mui/material/Tooltip';
import { boardIllustration, NO_ILLUSTRATION } from '@armature/core';
import { boardEditing } from '../board/board-editing';
import { boardService } from '../board/board.service';
import { useObservableValue } from 'src/lib/useObservable';
import { IllustrationMenu } from '../shared/illustrations/IllustrationMenu';
import { illustrationSrc } from '../shared/illustrations/illustration-options';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import type { IBoard } from '../board/board.model';

/**
 * The picture beside a board's heading (SPEC-INC-21, 21d): the illustration chosen for the board, or the one picked for
 * it until someone chooses. While the board can change, a button beside it opens the built in illustrations and No
 * picture.
 */
export function BannerPicture({ board, onChosen }: { board: IBoard; onChosen: (illustration: string) => void }) {
  const editing = useObservableValue(boardEditing.view$, () => boardEditing.current());
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  const shown = boardIllustration(board);

  function choose(illustration: string) {
    setAnchor(null);
    onChosen(illustration);
    boardService.setBoardIllustration(board.id, illustration).subscribe();
  }

  return (
    <div className="banner-picture">
      {shown && <img
          key={shown}
          className="banner-illustration"
          src={illustrationSrc(shown)}
          alt=""
          aria-hidden="true"
          onError={(event) => (event.currentTarget.style.display = 'none')}
        />}
      {editing.canChange && !editing.paused && (
        <>
          <Tooltip title={shown ? 'Change the picture' : 'Add a picture'}>
            <IconButton
              className="banner-picture-change"
              size="small"
              aria-label={shown ? 'Change the picture' : 'Add a picture'}
              onClick={(event) => setAnchor(event.currentTarget)}
            >
              <MatIcon>{shown ? 'edit' : 'add_photo_alternate'}</MatIcon>
            </IconButton>
          </Tooltip>
          <Popover
            open={anchor != null}
            anchorEl={anchor}
            onClose={() => setAnchor(null)}
            anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
            transformOrigin={{ vertical: 'top', horizontal: 'right' }}
          >
            <IllustrationMenu selected={shown} onPick={(option) => choose(option.id)} />
            <div className="banner-picture-none">
              <Button size="small" onClick={() => choose(NO_ILLUSTRATION)} disabled={!shown}>
                No picture
              </Button>
            </div>
          </Popover>
        </>
      )}
    </div>
  );
}
