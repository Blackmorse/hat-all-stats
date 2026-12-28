import { useState, type ReactNode } from 'react';
import { Col, Row } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import type { DreamTeamCardPlayer } from '../../../rest/models/player/DreamTeamPlayer';
import { ratingFormatter } from '../../Formatters';
import FormationSelector, { Formation } from '../../selectors/FormationSelector';
import DreamTeamPlayerCard from './DreamTeamPlayerCard';

type Role = 'keeper' | 'wingback' | 'defender' | 'midfielder' | 'forward' | 'winger';

const substituteRoles: Role[] = ['keeper', 'wingback', 'defender', 'midfielder', 'forward', 'winger'];

interface Props<Player extends DreamTeamCardPlayer> {
    players: Player[];
    controls?: ReactNode;
    showCountryFlags?: boolean;
    hideClubInfo?: boolean;
    uniquePlayers?: boolean;
    playerStat?: (player: Player) => ReactNode;
}

function outfieldLine(size: number, wide: Role, central: Role): Role[] {
    if (size === 2) return [central, central];
    return [wide, ...Array<Role>(size - 2).fill(central), wide];
}

export default function DreamTeamLineup<Player extends DreamTeamCardPlayer>({
    players, controls, showCountryFlags, hideClubInfo, uniquePlayers, playerStat,
}: Props<Player>) {
    const { t } = useTranslation();
    const [formation, setFormation] = useState(() => new Formation(4, 4, 2));
    const lines: Role[][] = [
        ['keeper'],
        outfieldLine(formation.defenders, 'wingback', 'defender'),
        outfieldLine(formation.midfielders, 'winger', 'midfielder'),
        Array<Role>(formation.forwards).fill('forward'),
    ];

    const usedPlayers = new Set<number>();
    const remainingByRole = Object.fromEntries(substituteRoles.map(role => [
        role, players.filter(player => player.role === role),
    ])) as Record<Role, Player[]>;

    function selectPlayer(role: Role) {
        const pool = remainingByRole[role];
        const index = uniquePlayers
            ? pool.findIndex(player => !usedPlayers.has(player.playerSortingKey.playerId))
            : 0;
        const player = index < 0 ? undefined : pool.splice(index, 1)[0];
        if (player) usedPlayers.add(player.playerSortingKey.playerId);
        return { role, player };
    }

    const starters = lines.map(line => line.map(selectPlayer));
    const substitutes = substituteRoles.map(selectPlayer);
    const totalRating = starters.flat().reduce((sum, slot) => sum + (slot.player?.rating ?? 0), 0);

    function renderSlot({ role, player }: ReturnType<typeof selectPlayer>, index: number) {
        return <Col xs={6} md={4} lg={2} key={`${role}-${index}`}>
            <DreamTeamPlayerCard
                dreamTeamPlayerPosition={{ player, position: t(`dream_team.${role}`) }}
                showTeamCountryFlag={showCountryFlags}
                hideClubInfo={hideClubInfo}
                stat={player && playerStat?.(player)}
            />
        </Col>;
    }

    return <>
        <div className="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
            <div className="d-flex gap-2">{t('dream_team.total')}: {ratingFormatter(totalRating)}</div>
            <div className="d-flex flex-wrap align-items-center gap-2">
                <FormationSelector currentFormation={formation} callback={setFormation} />
                {controls}
            </div>
        </div>
        {starters.filter(line => line.length > 0).map((line, index) =>
            <Row key={index} className="justify-content-center g-2 my-2">{line.map(renderSlot)}</Row>
        )}
        <div className="shadow-sm my-3 text-center bg-light border">{t('dream_team.substitions')}</div>
        <Row className="g-2">{substitutes.map(renderSlot)}</Row>
    </>;
}
