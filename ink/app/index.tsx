import { List, navigate, Row, Screen } from "ink";
import { graphicEq, settings } from "ink/icons";
import { useRadio } from "../lib/radio";
import { useSettings } from "../lib/settings";
import { STREAMS } from "../lib/streams";

export default function Stations() {
  const { open } = useRadio();
  const hideImages = useSettings()?.hideListImages ?? true;

  return (
    <Screen
      title="NTS Radio"
      wide
      leftAction={{ icon: settings, onPress: () => navigate("/settings") }}
      rightAction={{ icon: graphicEq, onPress: () => navigate("/playing") }}
    >
      <List
        items={STREAMS}
        gap={8}
        keyExtractor={(stream) => stream.id}
        renderItem={(stream) => (
          <Row
            image={hideImages ? undefined : stream.artwork}
            title={stream.title}
            titleMaxLines={1}
            onPress={() => open(stream)}
          />
        )}
      />
    </Screen>
  );
}
