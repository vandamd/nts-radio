import { List, navigate, Row, Screen } from "ink";
import { graphicEq } from "ink/icons";
import { useRadio } from "../lib/radio";
import { STREAMS } from "../lib/streams";

export default function Stations() {
  const { open } = useRadio();

  return (
    <Screen
      title="NTS Radio"
      wide
      rightAction={{ icon: graphicEq, onPress: () => navigate("/playing") }}
    >
      <List
        items={STREAMS}
        gap={8}
        keyExtractor={(stream) => stream.id}
        renderItem={(stream) => (
          <Row
            image={stream.artwork}
            title={stream.title}
            titleMaxLines={1}
            onPress={() => open(stream)}
          />
        )}
      />
    </Screen>
  );
}
