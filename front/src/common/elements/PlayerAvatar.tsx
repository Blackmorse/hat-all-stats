import PersonOutlinedIcon from '@mui/icons-material/PersonOutlined';
import type { AvatarPart } from '../../rest/models/player/PlayerDetails';

export default function PlayerAvatar({ parts, scale = 1 }: { parts: AvatarPart[]; scale?: number }) {
    return <div aria-hidden="true" className="position-relative flex-shrink-0 overflow-hidden rounded bg-light"
        style={{ width: 120 * scale, height: 160 * scale }}>
        <div className="position-absolute d-grid align-items-center justify-content-center"
            style={{ width: 120, height: 160, transform: `scale(${scale})`, transformOrigin: 'top left' }}>
            {parts.length === 0
                ? <PersonOutlinedIcon className="text-secondary" sx={{ fontSize: 56 }} />
                : parts.map(({ url, x, y }, index) => <img key={index} alt=""
                    src={new URL(url, 'https://hattrick.org').href} loading={scale < 1 ? 'lazy' : undefined}
                    className="position-absolute" style={{ left: x, top: y }} />)}
        </div>
    </div>;
}
