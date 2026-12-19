import { useEffect, useState } from 'react';
import { LoadingEnum } from '../common/enums/LoadingEnum';
import Layout from '../common/layouts/Layout';
import '../i18n';
import { getWorldData } from '../rest/clients/LevelDataClient';
import { Success } from '../rest/models/Https';
import WorldLeftLoadingMenu from '../world/WorldLeftLoadingMenu';
import WorldLeftMenu from '../world/WorldLeftMenu';
import WorldLevelDataProps from '../world/WorldLevelDataProps';
import WorldTopMenu from '../world/WorldTopMenu';
import Chatbot from './Chatbot';

const ChatbotLayout = () => {
    const [levelProps, setLevelProps] = useState<WorldLevelDataProps | undefined>(undefined)

    useEffect(() => {
        getWorldData((payload) => {
            if (payload.loadingEnum === LoadingEnum.OK) {
                setLevelProps((payload as Success<WorldLevelDataProps>).model)
            }
        })
    }, [])

    return <Layout
        topMenu={<WorldTopMenu levelProps={levelProps} />}
        leftMenu={<>
            <WorldLeftLoadingMenu worldLevelDataProps={levelProps} />
            <WorldLeftMenu worldLevelDataProps={levelProps} />
        </>}
        content={<Chatbot />}
    />
}

export default ChatbotLayout
