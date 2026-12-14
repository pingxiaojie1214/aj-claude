package com.xj.ajclaude;

import org.springaicommunity.agent.tools.FileSystemTools;
import org.springaicommunity.agent.tools.ShellTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.ai.session.compaction.RecursiveSummarizationCompactionStrategy;
import org.springframework.ai.session.compaction.SlidingWindowCompactionStrategy;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Flux;

import java.util.Scanner;

@SpringBootApplication
public class AjClaudeApplication {

    public static void main(String[] args) {
        SpringApplication.run(AjClaudeApplication.class, args);
    }


    @Bean
    CommandLineRunner commandLineRunner(DeepSeekChatModel deekSeekChatModel,
                                        //内部选择模型（唯一的）只配置一个模型的依赖,2个报错
                                        ChatClient.Builder chatClientBulider,
                                        ChatMemory chatMemory,
                                        SessionMemoryAdvisor sessionMemoryAdvisor,
                                        ToolService toolService,
                                        ToolCallbackProvider toolCallbackProvider){
        return args -> {

            //动态修改模型参数
            //对话代理（记忆、advisor大模型对话拦截器、结构化输入...）
            ChatClient chatClient = ChatClient.builder(deekSeekChatModel)
                    .defaultAdvisors(
                            //不带压缩的
                            //MessageChatMemoryAdvisor.builder(chatMemory).build()
                            sessionMemoryAdvisor,
                            SimpleLoggerAdvisor.builder().build()
                            )
                    .defaultTools(
                            FileSystemTools.builder().build(),
                            ShellTools.builder().build()
                    )
                    .defaultTools(toolCallbackProvider)
                    .build();


            //start the chat loop
            System.out.println("\n我是AJCode:.\n");

            try(Scanner scanner = new Scanner(System.in)){
                while(true){
                    System.out.println("\n> 你：");
                    String userMessage = scanner.nextLine();
                    // 底层采用tcp/ip 三次握手四次挥手的方式
                    /*String content = chatClient.prompt()
                            .user(userMessage)
                            .call()
                            .content();
                    System.out.println("\n> AI:"+content);
                            */
                    System.out.println("\n> AI:");
                    //底层采用sse长链接方式
                    Flux<String> content = chatClient.prompt()
                            .user(userMessage)
                            //.advisors(a -> a.param(ChatMemory.CONVERSATION_ID,"aj"))
                            .advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY,"aj"))
                            .stream()
                            .content();
                    content.doOnNext(System.out::print).blockLast();

                }
            }
        };
    }

    @Bean
    SessionMemoryAdvisor sessionMemoryAdvisor(DeepSeekChatModel deepSeekChatModel) {
        SessionService sessionService = DefaultSessionService.builder()
                .sessionRepository(InMemorySessionRepository.builder().build())
                .build();
        return SessionMemoryAdvisor.builder(sessionService)
                .defaultUserId("aj")
                //触发器超过1轮对话。
                // 对话前：你好--（获取event 0>1）--->LLM --->你好，有什么帮助 1轮不会触发 turn：0+1
                //我叫什么--（获取event 1>1）--->LLM 不会触发 turn：1+1
                //我叫什么--（获取event 2>1）--->LLM 触发
                .compactionTrigger(new TurnCountTrigger(1))
                //压缩策略
                .compactionStrategy(RecursiveSummarizationCompactionStrategy.builder(
                        ChatClient.builder(deepSeekChatModel).build()).maxEventsToKeep(10).overlapSize(2).build())
                .build();
    }

//    @Bean
//    SessionMemoryAdvisor sessionMemoryAdvisor() {
//        SessionService sessionService = DefaultSessionService.builder()
//                .sessionRepository(InMemorySessionRepository.builder().build())
//                .build();
//        return SessionMemoryAdvisor.builder(sessionService)
//                .defaultUserId("aj")
//                //触发器超过1轮对话。
//                // 对话前：你好--（获取event 0>1）--->LLM --->你好，有什么帮助 1轮不会触发 turn：0+1
//                //我叫什么--（获取event 1>1）--->LLM 不会触发 turn：1+1
//                //我叫什么--（获取event 2>1）--->LLM 触发
//                .compactionTrigger(new TurnCountTrigger(1))
//                //压缩策略，只硬截断，不生成摘要，按消息数
//                .compactionStrategy(SlidingWindowCompactionStrategy.builder().maxEvents(1).build())
//                .build();
//    }
}
