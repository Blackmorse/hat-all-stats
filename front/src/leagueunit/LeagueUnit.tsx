import { useMatch} from 'react-router';
import CountryLevelLayout from '../common/layouts/CountryLevelLayout';
import {getLeagueUnitData} from '../rest/clients/LevelDataClient';
import LeagueUnitLevelDataProps from './LeagueUnitLevelDataProps';
import pages from './LeagueUnitPages';
import LeagueUnitTopMenu from './LeagueUnitTopMenu';
import { PagesEnum } from '../common/enums/PagesEnum';

const pageAliases = new Map([[PagesEnum.TEAM_HATSTATS, PagesEnum.OVERVIEW]]);
const pageLabels = new Map([[PagesEnum.OVERVIEW, 'series_overview.hatstats_and_results']]);

const LeagueUnit = () => {
    const pagesMap = pages()
    const params = useMatch('leagueUnit/:leagueUnit')

    return <CountryLevelLayout<LeagueUnitLevelDataProps>
            pagesMap={pagesMap}
            pageAliases={pageAliases}
            pageLabels={pageLabels}
            fetchLevelData={callback => getLeagueUnitData(Number(params?.params.leagueUnit), callback)}
            documentTitle={levelProps => levelProps.leagueUnitName()}
            topMenu={levelProps => <LeagueUnitTopMenu levelProps={levelProps} />}
        />
}

export default LeagueUnit
