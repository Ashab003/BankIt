package com.project.BankIt_backend.assistant;

//chatToken proves to the AI service who is asking,
//toolToken is what the AI service sends back to us when it needs this customer's data
public record AssistantTokens(String chatToken, String toolToken) {

    //a record prints its values by default, and tokens must never end up in a log
    @Override
    public String toString() {
        return "AssistantTokens[hidden]";
    }
}
