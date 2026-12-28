// @vitest-environment jsdom

import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, expect, test, vi } from 'vitest';
import { LoadingEnum } from '../../common/enums/LoadingEnum';
import DreamTeamLineup from '../../common/pages/dreamteam/DreamTeamLineup';
import { getClubDreamTeam } from '../../rest/clients/TeamStatsClient';
import type DreamTeamPlayer from '../../rest/models/player/DreamTeamPlayer';
import type { ClubDreamTeamCategory } from '../../rest/models/team/ClubDreamTeamCandidate';
import ClubDreamTeam from './ClubDreamTeam';

vi.mock('../../rest/clients/TeamStatsClient', () => ({ getClubDreamTeam: vi.fn() }));
vi.mock('react-i18next', async importOriginal => ({
    ...await importOriginal(),
    useTranslation: () => ({ t: (key: string) => key, i18n: { resolvedLanguage: 'en' } }),
}));

afterEach(() => {
    cleanup();
    vi.clearAllMocks();
});

const keeper: DreamTeamPlayer = {
    playerSortingKey: {
        playerId: 1, firstName: 'Alex', lastName: 'Keeper',
        teamId: 2, teamName: 'Example Club', leagueUnitId: 3, leagueUnitName: 'IV.42',
        nationality: 1, leagueId: 1,
    },
    round: 1, role: 'keeper', rating: 8, ratingEndOfMatch: 8,
};

test('loads only the selected All-Time Dream Team mode and hides club and series links', () => {
    const categories: ClubDreamTeamCategory[] = ['performers', 'goalMachines', 'legends'];
    vi.mocked(getClubDreamTeam).mockImplementation((_teamId, category, callback) => {
        callback(LoadingEnum.OK, [{
            value: 8, avatar: [],
            player: {
                ...keeper,
                playerSortingKey: { ...keeper.playerSortingKey, lastName: category },
            },
        }]);
    });

    render(<ClubDreamTeam teamId={2} />);
    const modeSelector = screen.getByRole('combobox', { name: 'club_dream_team.ranking' });
    for (const category of categories) {
        if (category !== 'performers') fireEvent.change(modeSelector, { target: { value: category } });
        expect(screen.getByRole('link', { name: `Alex ${category}` })).toBeTruthy();
        expect(screen.queryByRole('link', { name: 'Example Club' })).toBeNull();
        expect(screen.queryByRole('link', { name: 'IV.42' })).toBeNull();
    }
    expect(vi.mocked(getClubDreamTeam).mock.calls.map(([teamId, category]) => [teamId, category]))
        .toEqual(categories.map(category => [2, category]));
});

test('the shared Dream Team lineup shows club and series links by default', () => {
    render(<DreamTeamLineup players={[keeper]} />);

    expect(screen.getByRole('link', { name: 'Example Club' })).toBeTruthy();
    expect(screen.getByRole('link', { name: 'IV.42' })).toBeTruthy();
});
