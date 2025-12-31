package org.example.Mappers;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.mapper.annotations.DaoFactory;
import com.datastax.oss.driver.api.mapper.annotations.Mapper;
import org.example.Dao.*;

@Mapper
public interface SnsMapper {

    @DaoFactory
    AccountDao accountDao();

    @DaoFactory
    AccountByEmailDao accountByEmailDao();

    @DaoFactory
    BoardDao boardDao();

    @DaoFactory
    BoardMemberDao boardMemberDao();

    @DaoFactory
    PostDao postDao();

    @DaoFactory
    PostByBoardDao postByBoardDao();

    @DaoFactory
    PostByCreatorDao postByCreatorDao();

    @DaoFactory
    CommentDao commentDao();

    @DaoFactory
    PostReactionDao postReactionDao();

    @DaoFactory
    CommentReactionDao commentReactionDao();

    static SnsMapperBuilder builder(CqlSession session) {
        return new SnsMapperBuilder(session);
    }
}
