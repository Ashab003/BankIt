from typing import Any, Literal

from langchain_core.language_models import BaseChatModel
from langchain_core.messages import AIMessage, AnyMessage, HumanMessage, SystemMessage
from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.graph import END, START, MessagesState, StateGraph
from langgraph.graph.state import CompiledStateGraph
from langgraph.prebuilt import ToolNode
from langgraph.runtime import Runtime

from app.memory.conversation import recent_messages
from app.prompts.system import build_system_prompt
from app.tools import ALL_TOOLS
from app.tools.context import AssistantContext

MAX_TOOL_ROUNDS = 5
NO_ANSWER = "Sorry, I could not work that out. Please try asking in a different way."


def count_tool_rounds(messages: list[AnyMessage]) -> int:
    """How often the LLM asked for tools since the customer's last message."""
    rounds = 0
    for message in reversed(messages):
        if isinstance(message, HumanMessage):
            break
        if isinstance(message, AIMessage) and message.tool_calls:
            rounds += 1
    return rounds


def without_repeat(text: str) -> str:
    """Sometimes the LLM writes its whole answer twice in a row. Keeps one of them."""
    text = text.strip()
    first = text[: len(text) // 2].strip()
    second = text[len(text) // 2 :].strip()
    # only whole sentences, a short answer like "55" is not a repeat
    return first if len(first) >= 20 and first == second else text


def build_assistant_graph(
    model: BaseChatModel, memory: BaseCheckpointSaver
) -> CompiledStateGraph:
    model_with_tools = model.bind_tools(ALL_TOOLS)

    async def assistant(state: MessagesState, runtime: Runtime[AssistantContext]) -> dict[str, Any]:
        # added on every call and never saved in the state, so the date is always right
        system = SystemMessage(build_system_prompt(runtime.context.today))
        reply = await model_with_tools.ainvoke([system, *recent_messages(state["messages"])])

        if not reply.tool_calls and not reply.text.strip():
            reply = AIMessage(NO_ANSWER)
        elif not reply.tool_calls:
            reply = reply.model_copy(update={"content": without_repeat(reply.text.replace("**", ""))})
        return {"messages": [reply]}

    def give_up(state: MessagesState) -> dict[str, Any]:
        return {"messages": [AIMessage(NO_ANSWER)]}

    def after_assistant(state: MessagesState) -> Literal["tools", "__end__"]:
        return "tools" if state["messages"][-1].tool_calls else END

    # checked after the tools ran, so every tool request in the history has its result
    def after_tools(state: MessagesState) -> Literal["assistant", "give_up"]:
        return "give_up" if count_tool_rounds(state["messages"]) >= MAX_TOOL_ROUNDS else "assistant"

    graph = StateGraph(MessagesState, context_schema=AssistantContext)
    graph.add_node("assistant", assistant)
    graph.add_node("tools", ToolNode(ALL_TOOLS))
    graph.add_node("give_up", give_up)

    graph.add_edge(START, "assistant")
    graph.add_conditional_edges("assistant", after_assistant)
    graph.add_conditional_edges("tools", after_tools)
    graph.add_edge("give_up", END)
    return graph.compile(checkpointer=memory)
