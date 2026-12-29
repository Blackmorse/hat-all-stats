import type { ReactNode } from 'react';
import { Card } from 'react-bootstrap';
import type { AvatarPart } from '../../rest/models/player/PlayerDetails';
import PlayerAvatar from './PlayerAvatar';

interface Props {
    title: string;
    icon: ReactNode;
    description?: string;
    playerName?: ReactNode;
    avatar?: AvatarPart[];
    children: ReactNode;
    note?: ReactNode;
    value?: string;
    footerLink?: ReactNode;
}

export default function PlayerRecordCard({ title, icon, description, playerName, avatar, children, note, value, footerLink }: Props) {
    return <Card as="article" className="h-100 shadow-sm">
        <Card.Header className="bg-white py-3">
            <div className="d-flex align-items-center gap-2">
                {icon}
                <h3 className="h5 mb-0">{title}</h3>
            </div>
            {description && <div className="small text-secondary mt-1">{description}</div>}
        </Card.Header>
        <Card.Body className="p-3">
            {playerName ? <div className="d-flex flex-wrap gap-3 align-items-center">
                <PlayerAvatar parts={avatar ?? []} />
                <div className="flex-grow-1" style={{ flexBasis: '8rem' }}>
                    <h4 className="h6 mb-2">{playerName}</h4>
                    {children}
                </div>
            </div> : children}
            {note && <p className="small text-secondary mb-0 mt-3">{note}</p>}
        </Card.Body>
        {value && <Card.Footer className="d-flex flex-wrap align-items-center justify-content-between gap-2 py-2">
            <strong className="fs-5">{value}</strong>
            {footerLink}
        </Card.Footer>}
    </Card>;
}
